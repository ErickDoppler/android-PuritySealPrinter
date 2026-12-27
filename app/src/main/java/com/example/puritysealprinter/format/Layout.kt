package com.example.puritysealprinter.format

import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.generator.Emblem
import com.example.puritysealprinter.generator.Markup

/** The look of one run of rendered text. */
data class GlyphSpec(
    val sizeDots: Int,
    val bold: Boolean,
    val scaleX: Float,
    val scaleY: Int,
    val typeface: SealTypeface,
)

/** Widths come from the platform; layout itself needs nothing else from it. */
fun interface TextMeasurer {
    fun width(text: String, spec: GlyphSpec): Float
}

sealed interface Item {
    data class Text(val text: String, val x: Float, val baseline: Int, val spec: GlyphSpec) : Item
    data class Divider(val centerY: Int, val left: Int, val right: Int) : Item
    data class Guide(val x: Int, val top: Int, val bottom: Int) : Item
}

data class RasterLayout(
    val widthDots: Int,
    val heightDots: Int,
    val items: List<Item>,
    /** Bottom edge of every line, for progress reporting. */
    val lineBottoms: List<Int>,
    val splitWords: Int,
)

/** One line for the printer's own font, padded with spaces exactly as sent. */
data class TextLine(
    val text: String,
    val bold: Boolean = false,
    /** Font B (9 x 17) instead of Font A (12 x 24). */
    val fontB: Boolean = false,
    val widthMultiple: Int = 1,
    val heightMultiple: Int = 1,
) {
    val cellWidth: Int get() = (if (fontB) 9 else 12) * widthMultiple
    val cellHeight: Int get() = (if (fontB) 17 else 24) * heightMultiple
}

data class TextModeLayout(
    val lines: List<TextLine>,
    val columns: Int,
    val splitWords: Int,
)

/** Splits words into lines no wider than [fits] allows. */
internal class Wrapper(private val fits: (String) -> Boolean) {
    var splitWords = 0
        private set

    fun wrap(text: String): List<String> {
        val lines = ArrayList<String>()
        var line = ""
        for (word in text.split(' ').filter { it.isNotEmpty() }) {
            val joined = if (line.isEmpty()) word else "$line $word"
            if (fits(joined)) {
                line = joined
                continue
            }
            if (line.isNotEmpty()) lines += line
            line = word
            // A word wider than the whole strip has to be broken; nothing is ever clipped.
            while (!fits(line) && line.length > 1) {
                var cut = line.length - 1
                while (cut > 1 && !fits(line.substring(0, cut) + "-")) cut--
                val hyphen = if (cut > 1 && fits(line.substring(0, cut) + "-")) "-" else ""
                lines += line.substring(0, cut) + hyphen
                line = line.substring(cut)
                splitWords++
            }
        }
        if (line.isNotEmpty()) lines += line
        return lines
    }
}

object RasterLayouter {
    private const val MARGIN = 4
    private const val GUIDE_GAP = 6
    private const val GLYPH_HEIGHT = 0.7f

    fun layout(
        markup: String,
        style: PrintStyle,
        profile: PrinterProfile,
        measurer: TextMeasurer,
        checkCancelled: () -> Unit = {},
    ): RasterLayout {
        val width = profile.printableDots
        val wanted = if (style.stripWidthMm <= 0) width else style.stripWidthMm * profile.dotsPerMm
        val strip = wanted.coerceIn(minOf(48, width), width)
        val stripLeft = (width - strip) / 2
        val inset = if (style.cutGuides) GUIDE_GAP else MARGIN
        val left = stripLeft + inset
        val available = strip - inset * 2

        val base = if (style.fontSize == FontSize.CUSTOM) style.customDots.coerceIn(10, 96) else style.fontSize.dots
        val scaleX = (if (style.condensed) 0.72f else 1f) * (if (style.doubleWidth) 2f else 1f)
        val scaleY = if (style.doubleHeight) 2 else 1

        val items = ArrayList<Item>()
        val bottoms = ArrayList<Int>()
        var split = 0
        var y = MARGIN

        for (block in Markup.parse(markup)) {
            checkCancelled()
            when (block.kind) {
                Markup.Kind.BLANK -> y += base * scaleY / 2
                Markup.Kind.EMBLEM, Markup.Kind.SMALL_EMBLEM -> {
                    val emblem = Emblem.byId(block.text) ?: continue
                    val scale = if (block.kind == Markup.Kind.EMBLEM) 1f else 0.6f
                    // The glyphs stand 0.7 of the type size tall, on the baseline.
                    var size = (base * scaleY * emblem.lines * scale / GLYPH_HEIGHT).toInt()
                    fun spec() = GlyphSpec(size, bold = false, scaleX = 1f, scaleY = 1, typeface = SealTypeface.CALIBAN)
                    val widest = available * 0.8f
                    val natural = measurer.width(emblem.glyph, spec())
                    if (natural > widest) size = (size * widest / natural).toInt()
                    val height = (size * GLYPH_HEIGHT).toInt() + 1
                    val x = left + (available - measurer.width(emblem.glyph, spec())) / 2f
                    items += Item.Text(emblem.glyph, maxOf(0f, x), y + height, spec())
                    y += height + base / 4
                    bottoms += y
                }
                Markup.Kind.DIVIDER -> {
                    val height = maxOf(18, base)
                    items += Item.Divider(y + height / 2, left, left + available)
                    y += height
                    bottoms += y
                }
                else -> {
                    val heading = block.kind == Markup.Kind.HEADING
                    val spec = GlyphSpec(
                        sizeDots = if (heading) base + base / 6 else base,
                        bold = style.bold || heading,
                        scaleX = scaleX,
                        scaleY = scaleY,
                        typeface = style.typeface,
                    )
                    val text = if (style.allCaps || heading) block.text.uppercase() else block.text
                    val wrapper = Wrapper { measurer.width(it, spec) <= available }
                    val pitch = spec.sizeDots * 5 / 4 * spec.scaleY + profile.lineSpacingDots
                    for (line in wrapper.wrap(text)) {
                        checkCancelled()
                        val measured = measurer.width(line, spec)
                        val x = if (block.kind == Markup.Kind.BODY) {
                            left.toFloat()
                        } else {
                            left + (available - measured) / 2f
                        }
                        items += Item.Text(line, maxOf(0f, x), y + spec.sizeDots * 17 / 20 * spec.scaleY, spec)
                        y += pitch
                        bottoms += y
                    }
                    split += wrapper.splitWords
                }
            }
        }
        y += MARGIN
        if (style.cutGuides && items.isNotEmpty()) {
            items += Item.Guide(maxOf(0, stripLeft), 0, y)
            items += Item.Guide(minOf(width - 1, stripLeft + strip - 1), 0, y)
        }
        return RasterLayout(width, y, items, bottoms, split)
    }
}

object TextModeLayouter {
    fun layout(
        markup: String,
        style: PrintStyle,
        profile: PrinterProfile,
        checkCancelled: () -> Unit = {},
    ): TextModeLayout {
        val fontB = style.condensed || style.fontSize == FontSize.TINY || style.fontSize == FontSize.SMALL
        var widthMultiple = 1
        var heightMultiple = 1
        when (style.fontSize) {
            FontSize.LARGE -> heightMultiple = 2
            FontSize.EXTRA_LARGE -> {
                widthMultiple = 2
                heightMultiple = 2
            }
            FontSize.CUSTOM -> {
                widthMultiple = style.customWidthMultiple.coerceIn(1, 8)
                heightMultiple = style.customHeightMultiple.coerceIn(1, 8)
            }
            else -> Unit
        }
        if (style.doubleWidth) widthMultiple = maxOf(widthMultiple, 2)
        if (style.doubleHeight) heightMultiple = maxOf(heightMultiple, 2)

        val cell = (if (fontB) 9 else 12) * widthMultiple
        val paper = maxOf(1, profile.printableDots / cell)
        val wanted = if (style.stripWidthMm <= 0) {
            paper
        } else {
            (style.stripWidthMm * profile.dotsPerMm / cell).coerceIn(minOf(6, paper), paper)
        }
        val guides = style.cutGuides && wanted >= 8
        val columns = if (guides) wanted - 4 else wanted
        val margin = " ".repeat((paper - wanted) / 2)

        fun line(content: String, centre: Boolean, bold: Boolean): TextLine {
            val pad = if (centre) (columns - content.length) / 2 else 0
            val inside = " ".repeat(maxOf(0, pad)) + content
            val framed = if (guides) ": " + inside.padEnd(columns) + " :" else inside
            return TextLine((margin + framed).trimEnd(), bold, fontB, widthMultiple, heightMultiple)
        }

        val lines = ArrayList<TextLine>()
        var split = 0
        for (block in Markup.parse(markup)) {
            checkCancelled()
            when (block.kind) {
                Markup.Kind.BLANK -> lines += line("", false, false)
                // The printer's own font has no emblems; the composer says so.
                Markup.Kind.EMBLEM, Markup.Kind.SMALL_EMBLEM -> Unit
                Markup.Kind.DIVIDER -> lines += line(divider(columns), true, style.bold)
                else -> {
                    val heading = block.kind == Markup.Kind.HEADING
                    val source = if (style.allCaps || heading) block.text.uppercase() else block.text
                    val wrapper = Wrapper { it.length <= columns }
                    for (wrapped in wrapper.wrap(source)) {
                        lines += line(wrapped, block.kind != Markup.Kind.BODY, style.bold || heading)
                    }
                    split += wrapper.splitWords
                }
            }
        }
        return TextModeLayout(lines, paper, split)
    }

    private fun divider(columns: Int): String {
        val arm = ((columns - 3) / 4).coerceIn(1, 6)
        val side = List(arm) { "-" }.joinToString(" ")
        val full = "$side * $side"
        return if (full.length <= columns) full else "*"
    }
}
