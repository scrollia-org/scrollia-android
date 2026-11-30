/**
 * Copyright (c) [2022 - Present] Stɑrry Shivɑm
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.scrollia.app.ui.screens.home.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.scrollia.app.api.BookAPI
import org.scrollia.app.api.models.Book
import org.scrollia.app.api.models.CategoryInfo
import org.scrollia.app.database.library.LibraryDao
import org.scrollia.app.database.progress.ProgressDao
import org.scrollia.app.helpers.PageResult
import org.scrollia.app.helpers.PagedState
import org.scrollia.app.helpers.Paginator
import org.scrollia.app.helpers.PreferenceUtil
import org.scrollia.app.helpers.SearchController
import org.scrollia.app.helpers.SearchState
import org.scrollia.app.helpers.book.BookCoverCache
import org.scrollia.app.helpers.book.BookLanguage

sealed class UserAction {
    data object SearchIconClicked : UserAction()
    data object CloseIconClicked : UserAction()
    data class TextFieldInput(val text: String) : UserAction()

    data class ApplyFilters(
        /** ISO codes to include; empty means every catalog language. */
        val languages: Set<String>,
        val genre: String?,
        val sortOption: SortOption
    ) : UserAction()
}

/** Values match GET /books?sort= (popular | title | author | added). */
enum class SortOption(val apiValue: String) {
    POPULARITY("popular"),
    ADDED("added"),
    TITLE("title"),
    AUTHOR("author")
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val bookAPI: BookAPI,
    private val preferenceUtil: PreferenceUtil,
    libraryDao: LibraryDao,
    progressDao: ProgressDao,
    private val bookCoverCache: BookCoverCache,
) : ViewModel() {
    private val _languages = mutableStateOf(loadPreferredLanguages())
    /** Selected catalog language ISO codes; empty = all languages. */
    val languages: State<Set<String>> = _languages

    var genre by mutableStateOf<String?>(null)
        private set
    var sortOption by mutableStateOf(SortOption.POPULARITY)
        private set

    // Non-empty categories from the backend; null when the endpoint is
    // unavailable, in which case the genre filter section is hidden.
    var genreOptions by mutableStateOf<List<CategoryInfo>?>(null)
        private set

    // Catalog languages from GET /site (ordered by edition count); empty until loaded.
    var languageOptions by mutableStateOf<List<BookLanguage>>(emptyList())
        private set

    val filtersActive: Boolean
        get() = languages.value.isNotEmpty() ||
                genre != null || sortOption != SortOption.POPULARITY

    // Books in progress for the "Continue reading" rail; empty hides the rail.
    var continueReading by mutableStateOf<List<ContinueReadingItem>>(emptyList())
        private set

    private val catalog = Paginator(
        scope = viewModelScope,
        idOf = Book::id,
        // Ordering comes from the API (?sort=); keep page order as returned.
        arrange = { it }
    ) { page ->
        // Only delay the first page, to show the shimmer instead of a flicker when Home
        // opens straight after the welcome screen.
        if (page == 1L) delay(400L)
        bookAPI.getAllBooks(
            page = page,
            languages = languages.value,
            topic = genre,
            sort = sortOption.apiValue
        ).map { bookSet ->
            PageResult(
                items = bookSet.books.filter {
                    it.formats.applicationepubzip != null && it.id !in HIDDEN_BOOK_IDS
                },
                hasNext = bookSet.next != null
            )
        }
    }

    val catalogState: StateFlow<PagedState<Book>> = catalog.state

    private val search = SearchController(scope = viewModelScope) { query ->
        bookAPI.searchBooks(query).map { bookSet ->
            bookSet.books.filter { it.formats.applicationepubzip != null }
        }
    }

    val searchState: StateFlow<SearchState<Book>> = search.state

    private var genresRequested = false
    private var siteRequested = false

    init {
        catalog.loadNext()
        loadSiteLanguages()
        loadGenres()
        // Room flows re-emit on every progress write, so the rail is current when the user
        // comes back from the reader.
        viewModelScope.launch {
            combine(
                libraryDao.getAllItemsAsFlow(),
                progressDao.getAllReaderItemsAsFlow()
            ) { library, progress -> ContinueReading.inProgress(library, progress) }
                .map { rows ->
                    rows.filter { (item, _) -> item.fileExist() }.map { (item, p) ->
                        ContinueReadingItem(
                            libraryItemId = item.id,
                            title = item.title,
                            authors = item.authors,
                            coverFile = bookCoverCache.coverFile(item),
                            progressPercent = p.progressPercent(),
                            progress = p.progress
                        )
                    }
                }
                .flowOn(Dispatchers.IO)
                .collect { continueReading = it }
        }
    }

    fun loadNextItems() = catalog.loadNext()

    fun retryCatalog() = catalog.retry()

    fun retrySearch() = search.retry()

    /**
     * Connectivity is back: retry only what failed for lack of it (or a failed later page).
     * Loaded items, query, filters and position are untouched.
     */
    fun onNetworkAvailable() {
        catalog.retryAfterReconnect()
        search.retryAfterReconnect()
        if (languageOptions.isEmpty() && !siteRequested) loadSiteLanguages()
        if (genreOptions == null && !genresRequested) loadGenres()
    }

    fun onAction(userAction: UserAction) {
        when (userAction) {
            UserAction.CloseIconClicked -> search.close()
            UserAction.SearchIconClicked -> search.open()
            is UserAction.TextFieldInput -> search.onTextChange(userAction.text)
            is UserAction.ApplyFilters -> {
                val languagesChanged = userAction.languages != languages.value
                val changed = languagesChanged ||
                        userAction.genre != genre || userAction.sortOption != sortOption
                if (!changed) return
                _languages.value = userAction.languages
                preferenceUtil.putString(
                    PreferenceUtil.PREFERRED_BOOK_LANG_STR,
                    encodeLanguages(userAction.languages)
                )
                genre = userAction.genre
                sortOption = userAction.sortOption
                if (languagesChanged) loadGenres()
                catalog.reset()
                catalog.loadNext()
            }
        }
    }

    private fun loadSiteLanguages() {
        siteRequested = true
        viewModelScope.launch {
            val site = bookAPI.getSite().getOrNull()
            languageOptions = site?.languages
                ?.entries
                ?.sortedByDescending { it.value }
                ?.mapNotNull { (code, _) ->
                    BookLanguage.fromIso(code).takeUnless { it == BookLanguage.AllBooks }
                }
                .orEmpty()
            siteRequested = languageOptions.isNotEmpty()
        }
    }

    private fun loadGenres() {
        genresRequested = true
        viewModelScope.launch {
            // Null hides the genre filter section.
            genreOptions = bookAPI.getCategories(languages.value)
                .getOrNull()
                ?.filter { it.count > 0 }
            genresRequested = genreOptions != null
        }
    }

    private fun loadPreferredLanguages(): Set<String> {
        val raw = preferenceUtil.getString(
            PreferenceUtil.PREFERRED_BOOK_LANG_STR,
            BookLanguage.AllBooks.isoCode
        )
        return decodeLanguages(raw)
    }

    companion object {
        // Books the catalog never lists.
        private val HIDDEN_BOOK_IDS = setOf(1513)

        /** Persist empty as `all`; otherwise comma-separated ISO codes. */
        fun encodeLanguages(codes: Set<String>): String =
            if (codes.isEmpty()) BookLanguage.AllBooks.isoCode
            else codes.sorted().joinToString(",")

        /** Accepts legacy single codes and comma-separated multi-select. */
        fun decodeLanguages(raw: String?): Set<String> {
            if (raw.isNullOrBlank() || raw.equals(BookLanguage.AllBooks.isoCode, ignoreCase = true)) {
                return emptySet()
            }
            return raw.split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && it != BookLanguage.AllBooks.isoCode }
                .toSet()
        }
    }
}
