package org.scrollia.app.account

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.scrollia.app.api.AccountApi
import org.scrollia.app.api.AccountRefused
import org.scrollia.app.api.models.Account
import org.scrollia.app.api.models.AccountBook
import org.scrollia.app.database.library.LibraryDao
import org.scrollia.app.database.library.LibraryItem
import org.scrollia.app.database.progress.ProgressDao
import org.scrollia.app.database.progress.ProgressData
import org.scrollia.app.epub.EpubParser
import org.scrollia.app.ui.screens.reader.main.viewmodel.ReaderAnchor
import org.scrollia.app.ui.screens.reader.main.viewmodel.ReaderPosition
import java.util.concurrent.ConcurrentHashMap

/**
 * The reader's optional account on this device: its key and the reading positions it shares
 * with other devices. Without a key nothing here contacts the network.
 */
class AccountRepository(
    val api: AccountApi,
    private val prefs: SharedPreferences,
    private val libraryDao: LibraryDao,
    private val progressDao: ProgressDao,
    private val epubParser: EpubParser,
    private val scope: CoroutineScope,
) {
    private val _key = MutableStateFlow(prefs.getString(KEY, null))

    /** The key of the account, or null when signed out. */
    val key = _key.asStateFlow()

    private val _account = MutableStateFlow<Account?>(null)

    /** The account once loaded; null when signed out or not known yet. */
    val account = _account.asStateFlow()

    private val _books = MutableStateFlow<List<AccountBook>>(emptyList())

    /** Books read on any device, the latest first. */
    val books = _books.asStateFlow()

    private val syncing = Mutex()
    private var soon: Job? = null
    private val measures = ConcurrentHashMap<String, BookMeasure>()

    suspend fun create() {
        enter(api.create())
    }

    /** Opens the account of [typed]; throws and changes nothing if there is none. */
    suspend fun signIn(typed: String) {
        val key = cleanKey(typed)
        val account = api.account(key)
        enter(key)
        _account.value = account
    }

    private fun enter(key: String) {
        _account.value = null
        prefs.edit(commit = true) { putString(KEY, key) } // It cannot be recovered: write it now
        _key.value = key
    }

    /** Leaves the account. The books and positions of this device stay. */
    fun signOut() {
        prefs.edit(commit = true) { remove(KEY) }
        _key.value = null
        _account.value = null
        _books.value = emptyList()
    }

    suspend fun delete() {
        signedIn { api.delete(it) }
        signOut()
    }

    suspend fun load(): Account = update { api.account(it) }

    /** Runs a call that answers with the account as it is now. */
    suspend fun update(call: suspend (String) -> Account): Account =
        signedIn(call).also { if (_key.value != null) _account.value = it }

    /** Runs [call] with the key. If the account was deleted elsewhere, signs out here too. */
    suspend fun <T> signedIn(call: suspend (String) -> T): T {
        val key = _key.value ?: throw AccountRefused(401, "key")
        try {
            return call(key)
        } catch (exc: AccountRefused) {
            if (exc.status == 401 && _key.value == key) signOut()
            throw exc
        }
    }

    // --- Reading positions -------------------------------------------------------------------

    /** Syncs at start, on signing in, and when the books of the library change. */
    suspend fun keepInSync() {
        combine(key, libraryDao.getAllItemsAsFlow().map { items ->
            items.filter { it.isFromCatalog() }.map { it.bookId }.toSet()
        }) { key, editions -> key to editions }
            .distinctUntilChanged()
            .collect { (key, _) -> if (key != null) syncSoon() }
    }

    /** Syncs in a moment, outliving the screen that asks. Failures wait for the next time. */
    @Synchronized
    fun syncSoon() {
        if (_key.value == null) return
        soon?.cancel()
        soon = scope.launch {
            delay(SETTLE_MS) // The reader may still be saving where it was
            quietly { sync() }
        }
    }

    suspend fun sync() = syncing.withLock {
        withContext(Dispatchers.IO) {
            signedIn { key ->
                val account = api.syncBooks(key, emptyList())
                val plan = SyncPlan.of(
                    libraryDao.getAllItemsAsFlow().first(), progressDao.getAllReaderItems(), account
                )
                plan.toApply.forEach { (item, book) -> quietly { apply(item, book) } }
                val positions = plan.toSend.mapNotNull { (item, reading) ->
                    quietly { positionOf(item, reading) }
                }
                val merged = if (positions.isEmpty()) account else api.syncBooks(key, positions)
                if (_key.value == key) _books.value = merged
            }
        }
    }

    /**
     * Before opening [item]: brings the position of another device if it is newer. Waits little,
     * because a book must open just as well without a connection.
     */
    suspend fun bringPosition(item: LibraryItem) {
        if (_key.value == null || !item.isFromCatalog()) return
        withTimeoutOrNull(OPEN_WAIT_MS) {
            quietly {
                val account = signedIn { api.syncBooks(it, emptyList()) }
                val reading = progressDao.getReaderData(item.id)
                SyncPlan.of(listOf(item), listOfNotNull(reading), account)
                    .toApply.forEach { (_, book) -> apply(item, book) }
            }
        }
    }

    private suspend fun positionOf(item: LibraryItem, reading: ProgressData): AccountBook {
        val fraction = if (reading.progress >= 1f) 1f else measure(item).fractionAt(
            ReaderAnchor(reading.lastChapterIndex, reading.lastChapterItemIndex)
        )
        return AccountBook(item.bookId, fraction, reading.lastReadTime)
    }

    private suspend fun apply(item: LibraryItem, book: AccountBook) {
        val planned = progressDao.getReaderData(item.id)
        val measure = measure(item)
        val anchor = measure.anchorAt(book.fraction)
        val finished = book.fraction >= FINISHED
        val existing = progressDao.getReaderData(item.id)
        // Read here while it was being measured: that reading is newer.
        if (existing?.lastReadTime != planned?.lastReadTime) return
        val reading = ProgressData(
            libraryItemId = item.id,
            lastChapterIndex = anchor.chapterIndex,
            lastReadTime = book.at,
            lastChapterItemIndex = anchor.itemIndex,
            progress = if (finished) 1f else ReaderPosition.bookFraction(
                anchor.chapterIndex, measure.chapterFraction(anchor), measure.chapterCount
            ),
            finished = existing?.finished == true || finished,
        )
        if (existing == null) {
            progressDao.insert(reading)
        } else {
            progressDao.update(reading.apply { id = existing.id })
        }
    }

    private suspend fun measure(item: LibraryItem): BookMeasure =
        measures[item.filePath] ?: withContext(Dispatchers.IO) {
            val book = epubParser.createLibraryBook(item.filePath, item.isImported)
            BookMeasure(book.chapters.map { chapter ->
                epubParser.getChapterBody(item.filePath, chapter).body
                    .map(BookMeasure::weightOf).toIntArray()
            })
        }.also { measures[item.filePath] = it }

    /** A sync never interrupts the reader: what fails is tried again the next time. */
    private inline fun <T> quietly(block: () -> T): T? = try {
        block()
    } catch (exc: CancellationException) {
        throw exc
    } catch (exc: Exception) {
        Log.d("AccountRepository", "Sync failed: ${exc.javaClass.simpleName}")
        null
    }

    companion object {
        private const val KEY = "key"
        private const val SETTLE_MS = 1_000L
        private const val OPEN_WAIT_MS = 2_500L

        /** From here on the web counts a book as finished. */
        const val FINISHED = 0.99f

        /**
         * What a reader types or pastes: any case, with or without dashes, and the letters that
         * no key has read as the digits they look like.
         */
        fun cleanKey(typed: String): String = typed.uppercase(java.util.Locale.ROOT)
            .replace('O', '0').replace('I', '1').replace('L', '1')
            .filter { it in '0'..'9' || it in 'A'..'Z' }

        fun readableKey(key: String): String = key.chunked(4).joinToString("-")
    }
}
