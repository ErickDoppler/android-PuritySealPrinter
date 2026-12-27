package com.example.puritysealprinter

import com.example.puritysealprinter.escpos.CodePage
import com.example.puritysealprinter.escpos.Encoding
import com.example.puritysealprinter.escpos.JobBuilder
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.escpos.Presets
import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.format.FontSize
import com.example.puritysealprinter.format.GlyphSpec
import com.example.puritysealprinter.format.Item
import com.example.puritysealprinter.format.MonoBitmap
import com.example.puritysealprinter.format.PreparedDocument
import com.example.puritysealprinter.format.PrintStyle
import com.example.puritysealprinter.format.RasterLayouter
import com.example.puritysealprinter.format.TextMeasurer
import com.example.puritysealprinter.format.TextModeLayouter
import com.example.puritysealprinter.generator.Category
import com.example.puritysealprinter.generator.GenerationRequest
import com.example.puritysealprinter.generator.Markup
import com.example.puritysealprinter.generator.TextFormat
import com.example.puritysealprinter.generator.TextGenerator
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintPipelineTest {
    private val markup = TextGenerator()
        .generate(GenerationRequest(Category.WARDING, TextFormat.SIGNATURE, 700, 3)).toMarkup()

    /** Every glyph 0.55 em wide: close enough to a serif to exercise wrapping. */
    private val measurer = TextMeasurer { text: String, spec: GlyphSpec ->
        text.length * spec.sizeDots * 0.55f * spec.scaleX
    }

    private fun words(text: String) = Markup.plainText(text).uppercase().replace("-", "").replace(Regex("[\\s:]"), "")

    @Test
    fun renderedLinesStayInsideTheStripAndLoseNoWords() {
        for (size in FontSize.entries) for (strip in listOf(0, 8, 20, 48)) {
            val style = PrintStyle(fontSize = size, stripWidthMm = strip, cutGuides = strip > 0)
            val layout = RasterLayouter.layout(markup, style, PrinterProfile(), measurer)
            val width = if (strip == 0) 384 else minOf(384, maxOf(48, strip * 8))
            val left = (384 - width) / 2
            val lines = layout.items.filterIsInstance<Item.Text>()
            for (line in lines) {
                assertTrue("$size $strip: ${line.text} starts outside", line.x >= left)
                assertTrue(
                    "$size $strip: ${line.text} is clipped",
                    line.x + measurer.width(line.text, line.spec) <= left + width + 0.5f,
                )
            }
            assertEquals(words(markup), words(lines.joinToString(" ") { it.text }))
        }
    }

    @Test
    fun printerFontLinesFitTheColumnsAndLoseNoWords() {
        for (size in FontSize.entries) for (strip in listOf(0, 16, 40)) for (guides in listOf(false, true)) {
            val style = PrintStyle(fontSize = size, stripWidthMm = strip, cutGuides = guides)
            val layout = TextModeLayouter.layout(markup, style, PrinterProfile(outputMode = OutputMode.TEXT))
            for (line in layout.lines) {
                assertTrue("$size: '${line.text}'", line.text.length * line.cellWidth <= 384)
            }
            val printed = layout.lines.joinToString(" ") { it.text.replace(":", " ") }
            val dividerFree = words(markup)
            assertEquals(dividerFree, words(printed.replace("*", "").replace("- ", "")))
        }
    }

    @Test
    fun rasterJobSendsTheBitmapInBands() {
        val image = MonoBitmap(384, 100, ByteArray(48 * 100) { (it % 251).toByte() })
        val document = PreparedDocument(OutputMode.RASTER, image, emptyList(), 100, listOf(50, 100), 10, emptyList())
        val job = JobBuilder.print("t", listOf(document), PrinterProfile(autoFeedMm = 0))

        assertArrayEquals(byteArrayOf(0x1B, 0x40), job.steps.first().bytes)
        val bands = job.steps.filter { it.bytes.size > 8 }
        assertEquals(5, bands.size) // 24, 24, 24, 24, 4
        assertArrayEquals(byteArrayOf(0x1D, 0x76, 0x30, 0, 48, 0, 24, 0), bands[0].bytes.copyOf(8))
        assertArrayEquals(byteArrayOf(0x1D, 0x76, 0x30, 0, 48, 0, 4, 0), bands[4].bytes.copyOf(8))
        val sent = bands.flatMap { it.bytes.drop(8) }.toByteArray()
        assertArrayEquals(image.data, sent)
        assertEquals(100, job.totalDots)
    }

    @Test
    fun cutterAndFeedAreOptional() {
        val image = MonoBitmap.blank(384, 8)
        val document = PreparedDocument(OutputMode.RASTER, image, emptyList(), 8, listOf(8), 0, emptyList())
        val cut = byteArrayOf(0x1D, 0x56, 66, 0)
        val without = JobBuilder.print("t", listOf(document), PrinterProfile())
        assertTrue(without.steps.none { it.bytes.contentEquals(cut) })
        assertEquals(8 + 14 * 8, without.totalDots)
        val with = JobBuilder.print("t", listOf(document), PrinterProfile(cutterEnabled = true))
        assertArrayEquals(cut, with.steps.last().bytes)
    }

    @Test
    fun presetsDescribeTheKnownPrinters() {
        assertEquals("yhk", Presets.suggestFor("YHK-CB7A").id)
        assertEquals("mtp2", Presets.suggestFor("MTP-II_F9CB").id)
        assertEquals("generic58", Presets.suggestFor("Printer001").id)
        // A graphics-only profile cannot be talked into text mode.
        val yhk = Presets.byId("yhk").profile.copy(outputMode = OutputMode.TEXT).sanitised()
        assertEquals(OutputMode.RASTER, yhk.outputMode)
    }

    @Test
    fun encodingKeepsOneCharacterPerColumn() {
        val encoded = Encoding.prepare("\u201Cfaith\u201D \u2014 caf\u00E9 \u2620", CodePage.ASCII)
        assertEquals("\"faith\" - cafe ?", encoded.text)
        assertEquals(1, encoded.replaced)
        assertEquals(encoded.text.length, encoded.bytes.size)
    }

    @Test
    fun turningHalfRoundTwiceChangesNothing() {
        val image = MonoBitmap(16, 3, byteArrayOf(1, 2, 3, 4, 5, -128))
        val turned = image.rotated180()
        assertTrue(turned.isBlack(15, 2) == image.isBlack(0, 0))
        assertArrayEquals(image.data, turned.rotated180().data)
    }
}
