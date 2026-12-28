package org.scrollia.app.account

import org.scrollia.app.epub.models.HtmlSpan
import org.scrollia.app.epub.models.ReaderItem
import org.scrollia.app.ui.screens.reader.main.viewmodel.ReaderAnchor
import org.scrollia.app.ui.screens.reader.main.viewmodel.ReaderPosition

/**
 * How much text each item of a book holds, to exchange positions with other devices.
 *
 * The app and the web split a book differently, so what travels is the fraction of its text
 * already read. The progress the app shows cannot be used: it gives every chapter the same
 * weight, and a one-page prologue would land the reader in another place on the web.
 *
 * @param chapters Weight of each item, by chapter.
 */
class BookMeasure(private val chapters: List<IntArray>) {

    val chapterCount get() = chapters.size

    private val total = chapters.sumOf { it.sum() }

    /** Fraction (0..1) of the text before [anchor]. */
    fun fractionAt(anchor: ReaderAnchor): Float {
        if (total == 0) return 0f
        val before = chapters.take(anchor.chapterIndex).sumOf { it.sum() } +
            (chapters.getOrNull(anchor.chapterIndex)?.take(anchor.itemIndex)?.sum() ?: 0)
        return before.toFloat() / total
    }

    /** Fraction (0..1) of its chapter before [anchor], as the app counts it: by items. */
    fun chapterFraction(anchor: ReaderAnchor): Float = ReaderPosition.chapterFraction(
        anchor.itemIndex, chapters.getOrNull(anchor.chapterIndex)?.size ?: 0
    )

    /** The item at a [fraction] of the text: the inverse of [fractionAt]. */
    fun anchorAt(fraction: Float): ReaderAnchor {
        // Half a character: undoes the rounding of the fraction, never reaches the next item.
        val target = fraction.toDouble().coerceIn(0.0, 1.0) * total + 0.5
        var last = ReaderAnchor(0, 0)
        var start = 0
        chapters.forEachIndexed { chapterIndex, items ->
            items.forEachIndexed { itemIndex, weight ->
                if (start > target) return last
                if (weight > 0) last = ReaderAnchor(chapterIndex, itemIndex)
                start += weight
            }
        }
        return last
    }

    companion object {
        private const val IMAGE_WEIGHT = 200 // As the web reader counts it

        fun weightOf(item: ReaderItem): Int = when (item) {
            is ReaderItem.Text -> item.spans.sumOf(::lengthOf)
            is ReaderItem.Blockquote -> item.spans.sumOf(::lengthOf)
            is ReaderItem.CodeBlock -> item.code.length
            is ReaderItem.Image -> IMAGE_WEIGHT
        }

        private fun lengthOf(span: HtmlSpan): Int = when (span) {
            is HtmlSpan.Text -> span.text.length
            is HtmlSpan.Tag -> span.children.sumOf(::lengthOf)
        }
    }
}
