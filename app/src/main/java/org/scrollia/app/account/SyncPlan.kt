package org.scrollia.app.account

import org.scrollia.app.api.models.AccountBook
import org.scrollia.app.database.library.LibraryItem
import org.scrollia.app.database.progress.ProgressData

/**
 * What to exchange with the account: positions [toSend] and positions [toApply] here. For each
 * book the latest reading wins.
 */
data class SyncPlan(
    val toSend: List<Pair<LibraryItem, ProgressData>>,
    val toApply: List<Pair<LibraryItem, AccountBook>>,
) {
    companion object {
        /** Below this a book was only opened: that must not erase a position from elsewhere. */
        private const val STARTED = 0.005f

        fun of(
            library: List<LibraryItem>,
            progress: List<ProgressData>,
            account: List<AccountBook>,
        ): SyncPlan {
            val readings = progress.associateBy { it.libraryItemId }
            val remote = account.associateBy { it.edition }
            val toSend = mutableListOf<Pair<LibraryItem, ProgressData>>()
            val toApply = mutableListOf<Pair<LibraryItem, AccountBook>>()
            // Imported books are the reader's own files: nothing about them leaves the device.
            library.filter { it.isFromCatalog() }.forEach { item ->
                val here = readings[item.id]?.takeIf { it.progress >= STARTED || it.finished }
                val there = remote[item.bookId]
                when {
                    here != null && here.lastReadTime > (there?.at ?: 0) -> toSend += item to here
                    there != null && there.at > (here?.lastReadTime ?: 0) &&
                        there.at != readings[item.id]?.lastReadTime -> toApply += item to there
                }
            }
            return SyncPlan(toSend, toApply)
        }
    }
}

fun LibraryItem.isFromCatalog() = !isImported && bookId > 0
