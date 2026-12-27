package com.example.puritysealprinter.format

import com.example.puritysealprinter.escpos.Encoding
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.generator.GenerationRequest
import com.example.puritysealprinter.generator.Markup
import com.example.puritysealprinter.generator.SealDocument
import com.example.puritysealprinter.generator.TextGenerator

object Composer {
    fun prepare(
        markup: String,
        style: PrintStyle,
        profile: PrinterProfile,
        checkCancelled: () -> Unit = {},
    ): PreparedDocument {
        val characters = Markup.plainText(markup).length
        val warnings = ArrayList<String>()
        val safe = profile.sanitised()

        return if (safe.outputMode == OutputMode.TEXT) {
            val layout = TextModeLayouter.layout(markup, style, safe, checkCancelled)
            // Draw what the printer will actually receive, substitutions included.
            var replaced = 0
            val lines = layout.lines.map { line ->
                val encoded = Encoding.prepare(line.text, safe.codePage)
                replaced += encoded.replaced
                line.copy(text = encoded.text)
            }
            if (replaced > 0) {
                warnings += "$replaced character(s) are not in ${safe.codePage.title} and print as '?'."
            }
            if (Markup.parse(markup).any { it.kind == Markup.Kind.EMBLEM || it.kind == Markup.Kind.SMALL_EMBLEM }) {
                warnings += "The printer's own font has no emblems, so they are left out. Use rendered graphics to print them."
            }
            if (layout.splitWords > 0) warnings += "Some words are too wide for the strip and are split."
            val (image, bottoms) = Renderer.drawTextLines(lines, safe, checkCancelled)
            PreparedDocument(OutputMode.TEXT, image, lines, image.height, bottoms, characters, warnings)
        } else {
            val layout = RasterLayouter.layout(markup, style, safe, Renderer, checkCancelled)
            if (layout.splitWords > 0) warnings += "Some words are too wide for the strip and are split."
            val image = Renderer.draw(layout, checkCancelled)
            PreparedDocument(
                OutputMode.RASTER, image, emptyList(), image.height, layout.lineBottoms, characters, warnings,
            )
        }
    }

    /** The paper a document would take, without drawing it. */
    fun heightDots(markup: String, style: PrintStyle, profile: PrinterProfile): Int {
        val safe = profile.sanitised()
        return if (safe.outputMode == OutputMode.TEXT) {
            TextModeLayouter.layout(markup, style, safe).lines.sumOf { it.cellHeight + safe.lineSpacingDots }
        } else {
            RasterLayouter.layout(markup, style, safe, Renderer).heightDots
        }
    }
}

/**
 * Finds the character budget whose document comes closest to a length on
 * paper, and returns that document. Sentences stay whole, so the result is
 * near the target and not exact.
 */
fun TextGenerator.generateToLength(
    request: GenerationRequest,
    targetDots: Int,
    heightOf: (String) -> Int,
): SealDocument {
    var chars = (targetDots / 2).coerceIn(TextGenerator.MIN_CHARS, TextGenerator.MAX_CHARS)
    var best: SealDocument? = null
    var bestError = Int.MAX_VALUE
    repeat(8) {
        val document = generate(request.copy(targetChars = chars))
        val height = heightOf(document.toMarkup()).coerceAtLeast(1)
        // Running over costs paper, so it counts for more than falling short.
        val error = if (height > targetDots) (height - targetDots) * 2 else targetDots - height
        if (error < bestError) {
            best = document
            bestError = error
        }
        val next = (chars.toLong() * targetDots / height).toInt()
            .coerceIn(TextGenerator.MIN_CHARS, TextGenerator.MAX_CHARS)
        if (next == chars) return best!!
        chars = next
    }
    return best!!
}
