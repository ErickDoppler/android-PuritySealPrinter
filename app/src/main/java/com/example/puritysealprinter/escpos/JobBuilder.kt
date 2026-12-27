package com.example.puritysealprinter.escpos

import com.example.puritysealprinter.format.MonoBitmap
import com.example.puritysealprinter.format.PreparedDocument
import com.example.puritysealprinter.format.TextLine
import java.io.ByteArrayOutputStream

/**
 * One complete printer command (or line). The engine may split its bytes into
 * several writes, and it knows when it has stopped part way through one.
 */
class PrintStep(
    val bytes: ByteArray,
    /** Paper this step advances. Drives pacing, progress and the estimate. */
    val advanceDots: Int = 0,
    /** Which seal of a batch, from 0. */
    val document: Int = 0,
    /** Lines of that seal finished once this step is sent. */
    val linesDone: Int = 0,
    /** Time the printer is given to act on this before anything else is sent. */
    val pauseMillis: Int = 0,
    /** Where lines end inside this step, in dots from its top; one command may hold a whole seal. */
    val lineEnds: List<Int> = emptyList(),
)

class PrintJob(
    val title: String,
    val steps: List<PrintStep>,
    val documents: Int,
    val totalLines: Int,
    val profile: PrinterProfile,
) {
    val totalDots: Int = steps.sumOf { it.advanceDots }
    val totalBytes: Int = steps.sumOf { it.bytes.size }

    /** Seconds the paper takes at the profile's rate. */
    val estimatedSeconds: Float get() = totalDots.toFloat() / (profile.feedRateMmS * profile.dotsPerMm)
}

object JobBuilder {
    private const val SEPARATOR_DOTS = 48

    fun print(
        title: String,
        documents: List<PreparedDocument>,
        profile: PrinterProfile,
        checkCancelled: () -> Unit = {},
    ): PrintJob {
        val p = profile.sanitised()
        val steps = ArrayList<PrintStep>()
        steps += setup(p, documents.any { it.mode == OutputMode.TEXT })
        var lines = 0
        documents.forEachIndexed { index, document ->
            checkCancelled()
            if (index > 0) steps += separator(p, document.mode, index)
            if (document.mode == OutputMode.TEXT) {
                text(steps, document.textLines, p, index, checkCancelled)
            } else {
                val image = if (p.rotate180) document.image.rotated180() else document.image
                raster(steps, image, document.lineBottoms, p, index, checkCancelled)
            }
            lines += document.lineCount
        }
        checkCancelled()
        steps += feed(p, p.autoFeedMm * p.dotsPerMm, maxOf(0, documents.lastIndex))
        // These printers expect a job to be closed with four line feeds, which also
        // brings the last line past the tear bar.
        if (p.initStyle == InitStyle.YHK) {
            steps += PrintStep(ByteArray(4) { EscPos.LF }, 4 * 24, maxOf(0, documents.lastIndex), Int.MAX_VALUE)
        }
        if (p.cutterEnabled) steps += PrintStep(EscPos.cut(), document = maxOf(0, documents.lastIndex))
        return PrintJob(title, steps, documents.size, lines, p)
    }

    /** Blank paper only, in small steps so it can be stopped. */
    fun feedOnly(profile: PrinterProfile, millimetres: Int): PrintJob {
        val p = profile.sanitised()
        val steps = ArrayList<PrintStep>()
        steps += setup(p, textMode = false)
        steps += feed(p, millimetres.coerceIn(1, 500) * p.dotsPerMm, 0)
        return PrintJob("Paper feed", steps, 1, 0, p)
    }

    private fun setup(p: PrinterProfile, textMode: Boolean): List<PrintStep> {
        val steps = ArrayList<PrintStep>()
        fun add(bytes: ByteArray) = steps.add(PrintStep(bytes))
        when (p.initStyle) {
            InitStyle.ESC_AT -> add(EscPos.initialize())
            InitStyle.YHK -> steps.add(PrintStep(EscPos.initialize(), pauseMillis = 500))
            InitStyle.NONE -> Unit
        }
        when (p.densityCommand) {
            DensityCommand.ESC_7 -> add(EscPos.heat(p.density))
            DensityCommand.GS_K -> add(EscPos.densityGsK(p.density))
            DensityCommand.GS_I -> steps.add(PrintStep(EscPos.densityGsI(p.density), pauseMillis = 200))
            DensityCommand.NONE -> Unit
        }
        if (p.speedSupported) add(EscPos.speedGsK(p.speedLevel))
        if (textMode) {
            if (p.cancelKanjiMode) add(EscPos.cancelKanji())
            p.codePage.escT?.let { add(EscPos.codePage(it)) }
            add(EscPos.alignLeft())
        }
        return steps
    }

    private fun raster(
        steps: MutableList<PrintStep>,
        image: MonoBitmap,
        lineBottoms: List<Int>,
        p: PrinterProfile,
        document: Int,
        checkCancelled: () -> Unit,
    ) {
        var top = 0
        var linesDone = 0
        while (top < image.height) {
            checkCancelled()
            val tallest = if (p.bandRows == PrinterProfile.WHOLE_SEAL) 0xFFFF else p.bandRows
            val rows = minOf(tallest, image.height - top)
            val header = EscPos.rasterHeader(image.bytesPerRow, rows)
            val band = header.copyOf(header.size + image.bytesPerRow * rows)
            image.data.copyInto(band, header.size, top * image.bytesPerRow, (top + rows) * image.bytesPerRow)
            val before = linesDone
            while (linesDone < lineBottoms.size && lineBottoms[linesDone] <= top + rows) linesDone++
            val ends = lineBottoms.subList(before, linesDone).map { it - top }
            top += rows
            steps += PrintStep(band, rows, document, linesDone, lineEnds = ends)
        }
    }

    private fun text(
        steps: MutableList<PrintStep>,
        lines: List<TextLine>,
        p: PrinterProfile,
        document: Int,
        checkCancelled: () -> Unit,
    ) {
        var fontB: Boolean? = null
        var bold: Boolean? = null
        var size: Pair<Int, Int>? = null
        var spacing: Int? = null
        lines.forEachIndexed { index, line ->
            checkCancelled()
            val out = ByteArrayOutputStream()
            if (fontB != line.fontB) {
                fontB = line.fontB
                out.write(EscPos.font(line.fontB))
            }
            if (bold != line.bold) {
                bold = line.bold
                out.write(EscPos.bold(line.bold))
            }
            val wanted = line.widthMultiple to line.heightMultiple
            if (size != wanted) {
                size = wanted
                out.write(EscPos.size(line.widthMultiple, line.heightMultiple))
            }
            val pitch = line.cellHeight + p.lineSpacingDots
            if (spacing != pitch) {
                spacing = pitch
                out.write(EscPos.lineSpacing(pitch))
            }
            out.write(Encoding.prepare(line.text, p.codePage).bytes)
            out.write(EscPos.LF.toInt())
            steps += PrintStep(out.toByteArray(), pitch, document, index + 1)
        }
        // Leave the printer in its normal state for whatever comes next.
        steps += PrintStep(EscPos.bold(false) + EscPos.size(1, 1) + EscPos.font(false), document = document, linesDone = lines.size)
    }

    /** A dashed cut line between two seals of a batch. */
    private fun separator(p: PrinterProfile, mode: OutputMode, document: Int): List<PrintStep> {
        if (mode == OutputMode.TEXT) {
            val columns = p.printableDots / 12
            val dashes = buildString { repeat(columns) { append(if (it % 2 == 0) '-' else ' ') } }
            val out = ByteArrayOutputStream()
            out.write(EscPos.font(false))
            out.write(EscPos.bold(false))
            out.write(EscPos.size(1, 1))
            out.write(EscPos.lineSpacing(SEPARATOR_DOTS))
            out.write(dashes.toByteArray(Charsets.US_ASCII))
            out.write(EscPos.LF.toInt())
            return listOf(PrintStep(out.toByteArray(), SEPARATOR_DOTS, document))
        }
        val bytesPerRow = p.printableDots / 8
        val header = EscPos.rasterHeader(bytesPerRow, SEPARATOR_DOTS)
        val band = header.copyOf(header.size + bytesPerRow * SEPARATOR_DOTS)
        val row = SEPARATOR_DOTS / 2
        for (x in 0 until bytesPerRow step 2) band[header.size + row * bytesPerRow + x] = 0xFF.toByte()
        return listOf(PrintStep(band, SEPARATOR_DOTS, document))
    }

    /** Blank paper, about 3 mm a step. */
    private fun feed(p: PrinterProfile, dots: Int, document: Int): List<PrintStep> {
        val steps = ArrayList<PrintStep>()
        var left = dots
        while (left > 0) {
            val now = minOf(left, 24)
            val bytes = when (p.feedMethod) {
                FeedMethod.ESC_J -> EscPos.feedDots(now)
                FeedMethod.LINE_FEED -> EscPos.lineSpacing(now) + byteArrayOf(EscPos.LF)
                FeedMethod.RASTER -> {
                    val header = EscPos.rasterHeader(p.printableDots / 8, now)
                    header.copyOf(header.size + p.printableDots / 8 * now)
                }
            }
            steps += PrintStep(bytes, now, document, Int.MAX_VALUE)
            left -= now
        }
        return steps
    }
}
