package org.scrollia.app.account

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.scrollia.app.api.models.AccountBook
import org.scrollia.app.database.library.LibraryItem
import org.scrollia.app.database.progress.ProgressData

class SyncPlanTest {

    private fun item(id: Int, imported: Boolean = false, edition: Int = id * 10) =
        LibraryItem(edition, "Book", "Author", "/b$id.epub", 0, imported).apply { this.id = id }

    private fun reading(id: Int, at: Long, progress: Float = 0.5f, finished: Boolean = false) =
        ProgressData(id, 1, lastReadTime = at, progress = progress, finished = finished)

    @Test
    fun `imported books never leave the device nor change`() {
        val plan = SyncPlan.of(
            listOf(item(1, imported = true), item(2, edition = -5), item(3, imported = true, edition = -1)),
            listOf(reading(1, 9), reading(2, 9), reading(3, 9)),
            listOf(AccountBook(10, 0.9f, 99))
        )
        assertThat(plan.toSend).isEmpty()
        assertThat(plan.toApply).isEmpty()
    }

    @Test
    fun `the latest reading wins on each side`() {
        val plan = SyncPlan.of(
            listOf(item(1), item(2), item(3), item(4)),
            listOf(reading(1, 20), reading(2, 10), reading(3, 15)),
            listOf(AccountBook(10, 0.1f, 10), AccountBook(20, 0.2f, 20), AccountBook(30, 0.3f, 15),
                AccountBook(40, 0.4f, 5), AccountBook(990, 0.9f, 99))
        )
        assertThat(plan.toSend.map { it.first.id }).containsExactly(1)
        assertThat(plan.toApply.map { it.first.id }).containsExactly(2, 4)
    }

    @Test
    fun `only opening a book does not erase a position from elsewhere`() {
        val opened = reading(1, 50, progress = 0.001f)
        val plan = SyncPlan.of(listOf(item(1)), listOf(opened), listOf(AccountBook(10, 0.4f, 10)))
        assertThat(plan.toSend).isEmpty()
        assertThat(plan.toApply).hasSize(1)
        assertThat(SyncPlan.of(listOf(item(1)), listOf(opened), emptyList()).toSend).isEmpty()
    }

    @Test
    fun `a position already applied is not applied again`() {
        val plan = SyncPlan.of(
            listOf(item(1)), listOf(reading(1, 10, progress = 0.001f)), listOf(AccountBook(10, 0.001f, 10))
        )
        assertThat(plan.toApply).isEmpty()
    }
}
