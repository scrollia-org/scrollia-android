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

package org.scrollia.app.ui.screens.detail.composables

import android.app.DownloadManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import org.scrollia.app.MainActivity
import org.scrollia.app.R
import org.scrollia.app.api.models.Edition
import org.scrollia.app.api.models.isAiTranslation
import org.scrollia.app.api.models.withEdition
import org.scrollia.app.helpers.Utils
import org.scrollia.app.helpers.WorkShare
import org.scrollia.app.helpers.book.BookUtils
import org.scrollia.app.helpers.getActivity
import org.scrollia.app.helpers.splitSynopsisNote
import org.scrollia.app.helpers.weakHapticFeedback
import org.scrollia.app.ui.common.AiMark
import org.scrollia.app.ui.common.BookDetailTopUI
import org.scrollia.app.ui.common.NetworkError
import org.scrollia.app.ui.common.ProgressDots
import org.scrollia.app.ui.screens.detail.viewmodels.BookDetailViewModel
import org.scrollia.app.ui.theme.frauncesFont
import org.scrollia.app.ui.theme.interFont
import org.scrollia.app.ui.theme.literataFont
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.scrollia.app.helpers.book.BookLanguage
import java.net.URI


@Composable
fun BookDetailScreen(
    bookId: String,
    navController: NavController,
    preferredLanguage: String? = null,
) {
    val context = LocalContext.current
    val viewModel: BookDetailViewModel = hiltViewModel()
    val state = viewModel.state

    val snackBarHostState = remember { SnackbarHostState() }
    Scaffold(
        snackbarHost = { SnackbarHost(snackBarHostState) },
        content = { paddingValues ->
            LaunchedEffect(key1 = true, block = {
                if (state.isLoading) viewModel.getBookDetails(bookId)
            })

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                var shareAction by remember { mutableStateOf<(() -> Unit)?>(null) }
                BookDetailTopBar(
                    onBackClicked = { navController.navigateUp() },
                    onShareClicked = shareAction
                )

                Crossfade(
                    targetState = state.isLoading,
                    label = "BookDetailLoadingCrossFade"
                ) { isLoading ->
                    if (isLoading) {
                        LaunchedEffect(Unit) { shareAction = null }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 65.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ProgressDots()
                        }
                    } else {
                        if (state.error != null) {
                            LaunchedEffect(Unit) { shareAction = null }
                            NetworkError(onRetryClicked = {
                                viewModel.getBookDetails(bookId)
                            })
                        } else {
                            BookDetailContents(
                                bookId = bookId,
                                viewModel = viewModel,
                                navController = navController,
                                snackBarHostState = snackBarHostState,
                                preferredLanguage = preferredLanguage,
                                onShareReady = { shareAction = it }
                            )
                        }
                    }

                }
            }
        })
}

@Composable
private fun BookDetailContents(
    bookId: String,
    viewModel: BookDetailViewModel,
    navController: NavController,
    snackBarHostState: SnackbarHostState,
    preferredLanguage: String? = null,
    onShareReady: ((() -> Unit)?) -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val settingsVM = (context.getActivity() as MainActivity).settingsViewModel

    val state = viewModel.state
    val coroutineScope = rememberCoroutineScope()
    // Get book details for this bookId.
    val book = remember { state.bookSet.books.first() }

    // A catalog entry is a WORK; its language editions come in book.editions.
    // The selected edition decides what gets downloaded and opened.
    val editions = book.editions
    var selectedEditionId by rememberSaveable { mutableStateOf<Int?>(null) }
    val deviceLang = LocalLocale.current.platformLocale.language
    val linkLang = preferredLanguage?.substringBefore('-')?.takeIf { it.isNotBlank() }
    // App Links (and share) may reopen the same work with another lang while
    // this screen is still on the back stack — honour preferredLanguage then.
    LaunchedEffect(linkLang, editions) {
        if (editions.isEmpty()) return@LaunchedEffect
        val fromLink = linkLang?.let { lang ->
            editions.firstOrNull { lang in it.languages }?.id
        }
        if (fromLink != null) {
            selectedEditionId = fromLink
            return@LaunchedEffect
        }
        if (selectedEditionId != null) return@LaunchedEffect
        val requestedId = bookId.toIntOrNull()
        selectedEditionId = when {
            requestedId != null && editions.any { it.id == requestedId } ->
                requestedId
            else ->
                editions.firstOrNull { deviceLang in it.languages }?.id ?: book.id
        }
    }
    val displayBook = remember(book, selectedEditionId) {
        book.withEdition(selectedEditionId)
    }
    val authors = remember { BookUtils.getAuthorsAsString(book.authors) }
    LaunchedEffect(displayBook.id, displayBook.title, authors) {
        onShareReady {
            WorkShare.share(
                context = context,
                title = displayBook.title,
                author = authors,
                editionOrWorkId = displayBook.id,
                language = displayBook.languages.firstOrNull(),
            )
        }
    }
    DisposableEffect(Unit) {
        onDispose { onShareReady(null) }
    }
    // The library stores edition ids; refresh the item when the selected
    // edition changes so the button reflects that edition's download state.
    LaunchedEffect(displayBook.id) {
        viewModel.reFetchLibraryItem(displayBook.id) {}
    }
    LaunchedEffect(displayBook.id, displayBook.title) {
        viewModel.getExtraInfo(displayBook.id, displayBook.title)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        BookDetailTopUI(
            title = displayBook.title,
            authors = authors,
            imageData = state.extraInfo.coverImage.ifEmpty { displayBook.formats.imagejpeg },
            currentThemeMode = settingsVM.getCurrentTheme()
        )

        if (editions.size > 1) {
            EditionSelector(
                editions = editions,
                selectedEditionId = selectedEditionId ?: book.id,
                onEditionSelected = { selectedEditionId = it }
            )
        }

        val pageCount = if (state.extraInfoBookId == displayBook.id &&
            state.extraInfo.pageCount > 0
        ) {
            state.extraInfo.pageCount.toString()
        } else {
            ""
        }
        var buttonText by remember { mutableStateOf("") }
        var progressState by remember { mutableFloatStateOf(0f) }
        var showProgressBar by remember { mutableStateOf(false) }
        val downloads by viewModel.bookDownloader.downloads.collectAsState()
        val downloadInfo = downloads[displayBook.id]

        LaunchedEffect(displayBook.id, downloadInfo?.status) {
            viewModel.reFetchLibraryItem(displayBook.id) {}
        }

        LaunchedEffect(state.bookLibraryItem, displayBook.id, downloadInfo) {
            val active = downloadInfo?.status in listOf(
                DownloadManager.STATUS_PENDING,
                DownloadManager.STATUS_RUNNING,
                DownloadManager.STATUS_PAUSED
            )
            showProgressBar = active
            progressState = downloadInfo?.progress ?: 0f
            buttonText = when {
                active -> context.getString(R.string.cancel)
                downloadInfo?.status == DownloadManager.STATUS_FAILED ->
                    context.getString(R.string.download_retry)
                state.bookLibraryItem != null -> context.getString(R.string.read_book_button)
                else -> context.getString(R.string.download_book_button)
            }
        }

        MiddleBar(
            bookLang = BookUtils.getLanguagesAsString(displayBook.languages),
            pageCount = pageCount,
            downloadCount = Utils.prettyCount(displayBook.downloadCount),
            progressValue = progressState,
            buttonText = buttonText,
            showProgressBar = showProgressBar
        ) {
            when (buttonText) {
                context.getString(R.string.read_book_button) -> {
                    /**
                     *  Library item could be null if we reload the screen
                     *  while some download was running, in that case we'll
                     *  de-attach from our old state where download function
                     *  will update library item and our new state will have
                     *  no library item, i.e. null.
                     */
                    if (state.bookLibraryItem == null) {
                        viewModel.reFetchLibraryItem(
                            bookId = displayBook.id,
                            onComplete = { libraryItem ->
                                BookUtils.openBookFile(
                                    context = context,
                                    libraryItem = libraryItem
                                )
                            }
                        )
                    } else {
                        BookUtils.openBookFile(
                            context = context,
                            libraryItem = state.bookLibraryItem
                        )
                    }
                }

                context.getString(R.string.download_book_button),
                context.getString(R.string.download_retry) -> {
                    view.weakHapticFeedback()
                    viewModel.downloadBook(displayBook)
                    coroutineScope.launch {
                        snackBarHostState.showSnackbar(
                            message = context.getString(R.string.download_started),
                        )
                    }
                }

                context.getString(R.string.cancel) -> {
                    viewModel.bookDownloader.cancelDownload(
                        viewModel.bookDownloader.getRunningDownload(displayBook.id)?.downloadId
                    )
                }
            }
        }

        val selectedEdition = editions.firstOrNull { it.id == displayBook.id }
            ?: editions.firstOrNull { it.id == selectedEditionId }
        if (selectedEdition != null) {
            EditionProvenance(edition = selectedEdition)
        }

        val rawSynopsis = state.extraInfo.description
            .takeIf { state.extraInfoBookId == displayBook.id && it.isNotEmpty() }
            ?.replace(
                Regex("(?m)^Source:"),
                stringResource(id = R.string.attribution_source)
            )
        val parts = rawSynopsis?.let { splitSynopsisNote(it) }

        Row(
            modifier = Modifier.padding(start = 13.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(id = R.string.book_synopsis),
                fontSize = 18.sp,
                fontFamily = frauncesFont,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (parts?.ai == true) {
                AiMark(fullLabel = stringResource(id = R.string.synopsis_ai))
            }
        }

        if (parts != null && parts.body.isNotEmpty()) {
            Text(
                text = parts.body,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                fontFamily = literataFont,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (parts.attribution.isNotEmpty()) {
                Text(
                    text = parts.attribution,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                    fontFamily = interFont,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            NoSynopsisUI()
        }
    }
}

/**
 * Honest provenance under the download action (DESIGN.md §24.1): original,
 * human translation, or AI translation — soft ink, gold sparkle only for AI.
 */
@Composable
private fun EditionProvenance(edition: Edition) {
    val credit = editionCreditLine(edition)
    val ai = edition.isAiTranslation()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .semantics { contentDescription = credit },
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (ai) {
            Icon(
                imageVector = ImageVector.vectorResource(id = R.drawable.ic_ai_mark),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp)
            )
        }
        Text(
            text = credit,
            modifier = Modifier.weight(1f),
            fontFamily = interFont,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun editionCreditLine(edition: Edition): String {
    val kind = when {
        edition.isAiTranslation() -> stringResource(id = R.string.edition_ai_translation)
        edition.process == "human" || humanTranslators(edition).isNotEmpty() -> {
            val names = humanTranslators(edition)
            if (names.isNotEmpty()) {
                stringResource(id = R.string.edition_translated_by, names)
            } else {
                stringResource(id = R.string.edition_human_translation)
            }
        }
        else -> stringResource(id = R.string.edition_original)
    }
    val source = sourceLabel(edition) ?: return kind
    return "$kind · ${stringResource(id = R.string.edition_source, source)}"
}

private fun humanTranslators(edition: Edition): String =
    edition.translators
        .map { it.name.trim() }
        .filter { it.isNotBlank() && !it.equals("Scrollia", ignoreCase = true) }
        .map { name ->
            val parts = name.split(',').map(String::trim).filter { it.isNotEmpty() }
            if (parts.size == 2) "${parts[1]} ${parts[0]}" else name
        }
        .joinToString(", ")

private fun sourceLabel(edition: Edition): String? {
    val host = runCatching { edition.sourceUrl?.let { URI(it).host.orEmpty().lowercase() } }
        .getOrNull()
        .orEmpty()
    return when {
        "gutenberg.org" in host -> "Project Gutenberg"
        "standardebooks.org" in host -> "Standard Ebooks"
        "liberliber.it" in host -> "Liber Liber"
        "wikisource.org" in host -> "Wikisource"
        edition.source == "gutenberg" -> "Project Gutenberg"
        edition.source == "standardebooks" -> "Standard Ebooks"
        edition.source == "liberliber" || edition.source == "manuzio" -> "Liber Liber"
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditionSelector(
    editions: List<Edition>,
    selectedEditionId: Int,
    onEditionSelected: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedEdition = editions.firstOrNull { it.id == selectedEditionId } ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Text(
            text = stringResource(id = R.string.detail_select_language).uppercase(),
            fontFamily = interFont,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 1.2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it }
        ) {
            OutlinedTextField(
                value = BookLanguage.endonym(selectedEdition.languages.firstOrNull() ?: ""),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = interFont),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                editions.forEach { edition ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = BookLanguage.endonym(edition.languages.firstOrNull() ?: ""),
                                fontFamily = interFont
                            )
                        },
                        onClick = {
                            onEditionSelected(edition.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiddleBar(
    bookLang: String,
    pageCount: String,
    downloadCount: String,
    progressValue: Float,
    buttonText: String,
    showProgressBar: Boolean,
    onButtonClick: () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = progressValue,
        label = "download progress bar"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedVisibility(visible = showProgressBar) {
            if (progressValue > 0f) {
                // Determinate progress bar.
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .padding(start = 14.dp, end = 14.dp, top = 6.dp)
                        .clip(RoundedCornerShape(40.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                // Indeterminate progress bar.
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .padding(start = 14.dp, end = 14.dp, top = 6.dp)
                        .clip(RoundedCornerShape(40.dp))
                )
            }
        }


        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 75.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val chips = buildList {
                    if (bookLang.isNotEmpty()) add(R.drawable.ic_book_language to bookLang)
                    if (pageCount.isNotEmpty()) add(R.drawable.ic_book_pages to pageCount)
                    if (downloadCount.isNotEmpty()) add(R.drawable.ic_book_downloads to downloadCount)
                }
                chips.forEachIndexed { index, (iconRes, text) ->
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = ImageVector.vectorResource(id = iconRes),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            Text(
                                text = text,
                                fontSize = 16.sp,
                                fontFamily = interFont,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                    if (index < chips.lastIndex) {
                        VerticalDivider(
                            modifier = Modifier
                                .fillMaxHeight(0.6f)
                                .width(1.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }

        Card(
            onClick = { onButtonClick() },
            modifier = Modifier
                .height(75.dp)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = buttonText,
                    fontSize = 17.sp,
                    fontFamily = interFont,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun BookDetailTopBar(
    onBackClicked: () -> Unit,
    onShareClicked: (() -> Unit)?,
) {
    val view = LocalView.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .padding(start = 22.dp, end = 8.dp, top = 16.dp, bottom = 16.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp))
                .clickable {
                    view.weakHapticFeedback()
                    onBackClicked()
                }
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(id = R.string.back_button_desc),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(14.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = stringResource(id = R.string.book_detail_header),
            modifier = Modifier.padding(bottom = 2.dp),
            color = MaterialTheme.colorScheme.onBackground,
            fontStyle = MaterialTheme.typography.headlineMedium.fontStyle,
            fontFamily = frauncesFont,
            fontSize = 22.sp
        )

        Spacer(modifier = Modifier.weight(1f))

        if (onShareClicked != null) {
            Box(
                modifier = Modifier
                    .padding(start = 8.dp, end = 22.dp, top = 16.dp, bottom = 16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp))
                    .clickable {
                        view.weakHapticFeedback()
                        onShareClicked()
                    }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(id = R.string.share),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.width(70.dp))
        }
    }
}

@Composable
private fun NoSynopsisUI() {
    Text(
        text = stringResource(id = R.string.book_synopsis_not_found),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        fontFamily = literataFont,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}


@Composable
@Preview
fun MiddleBarPreview(modifier: Modifier = Modifier) {
    MiddleBar(
        bookLang = "English",
        pageCount = "256",
        downloadCount = "1.2K",
        progressValue = 0.5f,
        buttonText = "Download",
        showProgressBar = true,
        onButtonClick = {}
    )
}

/*
@Composable
@Preview(showBackground = true)
fun BookDetailScreenPreview() {
    BookDetailScreen(
        bookId = "0",
        navController = rememberNavController(),
    )
}*/
