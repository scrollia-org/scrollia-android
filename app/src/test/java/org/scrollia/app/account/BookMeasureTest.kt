package org.scrollia.app.account

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.scrollia.app.epub.models.HtmlSpan
import org.scrollia.app.epub.models.ReaderItem
import org.scrollia.app.ui.screens.reader.main.viewmodel.ReaderAnchor

class BookMeasureTest {

    // A one-line prologue, an empty chapter and a long chapter.
    private val measure = BookMeasure(listOf(intArrayOf(10), intArrayOf(), intArrayOf(40, 0, 30, 20)))

    @Test
    fun `counts text, not chapters`() {
        assertThat(measure.fractionAt(ReaderAnchor(0, 0))).isEqualTo(0f)
        assertThat(measure.fractionAt(ReaderAnchor(2, 0))).isWithin(1e-6f).of(0.1f)
        assertThat(measure.fractionAt(ReaderAnchor(2, 2))).isWithin(1e-6f).of(0.5f)
    }

    @Test
    fun `a fraction returns to the item it came from`() {
        val book = BookMeasure(List(400) { c -> IntArray(60) { 20 + (c * 31 + it * 17) % 900 } })
        for (chapter in 0 until 400 step 7) for (item in 0 until 60 step 11) {
            val anchor = ReaderAnchor(chapter, item)
            assertThat(book.anchorAt(book.fractionAt(anchor))).isEqualTo(anchor)
        }
    }

    @Test
    fun `any fraction lands inside the book`() {
        assertThat(measure.anchorAt(1f)).isEqualTo(ReaderAnchor(2, 3))
        assertThat(measure.anchorAt(0.3f)).isEqualTo(ReaderAnchor(2, 0))
        assertThat(measure.anchorAt(-1f)).isEqualTo(ReaderAnchor(0, 0))
        assertThat(BookMeasure(emptyList()).anchorAt(0.5f)).isEqualTo(ReaderAnchor(0, 0))
        assertThat(BookMeasure(emptyList()).fractionAt(ReaderAnchor(3, 3))).isEqualTo(0f)
    }

    @Test
    fun `weighs nested text and images`() {
        val text = ReaderItem.Text(listOf(HtmlSpan.Text("abc"),
            HtmlSpan.Tag("em", emptyMap(), listOf(HtmlSpan.Text("de")))))
        assertThat(BookMeasure.weightOf(text)).isEqualTo(5)
        assertThat(BookMeasure.weightOf(ReaderItem.Image("a.png", 1f))).isEqualTo(200)
    }
}
