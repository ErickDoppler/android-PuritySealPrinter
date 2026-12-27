package com.example.puritysealprinter.format

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.escpos.PrinterProfile

/**
 * A document made ready for one printer profile and style. The preview shows
 * [image] and the job is built from the same object, so what is seen is what is
 * sent. In graphics mode [image] is the data itself; in printer-font mode it is
 * a drawing of [textLines], whose glyph shapes the printer's firmware decides.
 */
class PreparedDocument(
    val mode: OutputMode,
    val image: MonoBitmap,
    val textLines: List<TextLine>,
    /** Paper the text occupies, in dots. */
    val heightDots: Int,
    val lineBottoms: List<Int>,
    val characters: Int,
    val warnings: List<String>,
) {
    val lineCount: Int get() = lineBottoms.size
    fun lengthMm(profile: PrinterProfile): Float = heightDots.toFloat() / profile.dotsPerMm
}

class DocumentTooLargeException(rows: Int) :
    Exception("The text is too long for one seal (${rows / 8 / 10} cm of paper). Shorten it or split it.")

object Renderer : TextMeasurer {
    /** Five metres; far past any seal and still safe to hold in memory. */
    const val MAX_ROWS = 40_000

    /** The bundled seal face, set once when the app starts. */
    @Volatile
    var calibanFace: Typeface = Typeface.SERIF

    private val paint = Paint().apply {
        isAntiAlias = true
        color = Color.BLACK
        isSubpixelText = false
    }

    private fun configure(target: Paint, spec: GlyphSpec) {
        val family = when (spec.typeface) {
            SealTypeface.CALIBAN -> calibanFace
            SealTypeface.SERIF -> Typeface.SERIF
            SealTypeface.SANS -> Typeface.SANS_SERIF
            SealTypeface.MONO -> Typeface.MONOSPACE
        }
        target.typeface = Typeface.create(family, if (spec.bold) Typeface.BOLD else Typeface.NORMAL)
        target.textSize = spec.sizeDots.toFloat()
        target.textScaleX = spec.scaleX
    }

    @Synchronized
    override fun width(text: String, spec: GlyphSpec): Float {
        configure(paint, spec)
        return paint.measureText(text)
    }

    fun draw(layout: RasterLayout, checkCancelled: () -> Unit = {}): MonoBitmap {
        val height = maxOf(1, layout.heightDots)
        if (height > MAX_ROWS) throw DocumentTooLargeException(height)
        val ink = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
        }
        return rasterise(layout.widthDots, height, checkCancelled) { canvas, top, bottom ->
            for (item in layout.items) {
                when (item) {
                    is Item.Text -> {
                        val reach = item.spec.sizeDots * item.spec.scaleY * 2
                        if (item.baseline + reach < top || item.baseline - reach > bottom) continue
                        configure(ink, item.spec)
                        canvas.save()
                        canvas.translate(item.x, item.baseline.toFloat())
                        canvas.scale(1f, item.spec.scaleY.toFloat())
                        canvas.drawText(item.text, 0f, 0f, ink)
                        canvas.restore()
                    }
                    is Item.Divider -> drawDivider(canvas, item, ink)
                    is Item.Guide -> {
                        var y = item.top
                        while (y < item.bottom) {
                            canvas.drawRect(
                                item.x.toFloat(), y.toFloat(), item.x + 1f,
                                minOf(y + 10, item.bottom).toFloat(), ink,
                            )
                            y += 16
                        }
                    }
                }
            }
        }
    }

    /** Two tapering rules with a lozenge between them. */
    private fun drawDivider(canvas: Canvas, item: Item.Divider, ink: Paint) {
        val mid = (item.left + item.right) / 2f
        val y = item.centerY.toFloat()
        val half = (item.right - item.left) / 2f
        val gem = minOf(7f, half / 3f)
        fun shape(vararg points: Float) {
            val path = Path()
            path.moveTo(points[0], points[1])
            var i = 2
            while (i < points.size) {
                path.lineTo(points[i], points[i + 1])
                i += 2
            }
            path.close()
            canvas.drawPath(path, ink)
        }
        shape(mid, y - gem, mid + gem, y, mid, y + gem, mid - gem, y)
        shape(item.left + half * 0.1f, y, mid - gem - 4, y - 2f, mid - gem - 4, y + 2f)
        shape(item.right - half * 0.1f, y, mid + gem + 4, y - 2f, mid + gem + 4, y + 2f)
    }

    /** Draws the printer-font lines in their real character cells. */
    fun drawTextLines(
        lines: List<TextLine>,
        profile: PrinterProfile,
        checkCancelled: () -> Unit = {},
    ): Pair<MonoBitmap, List<Int>> {
        val tops = ArrayList<Int>(lines.size)
        var y = 0
        for (line in lines) {
            tops += y
            y += line.cellHeight + profile.lineSpacingDots
        }
        val height = maxOf(1, y)
        if (height > MAX_ROWS) throw DocumentTooLargeException(height)
        val bottoms = lines.indices.map { tops[it] + lines[it].cellHeight + profile.lineSpacingDots }
        val ink = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
        }
        val image = rasterise(profile.printableDots, height, checkCancelled) { canvas, top, bottom ->
            lines.forEachIndexed { index, line ->
                val lineTop = tops[index]
                if (lineTop + line.cellHeight < top || lineTop > bottom) return@forEachIndexed
                val baseWidth = if (line.fontB) 9f else 12f
                val baseHeight = if (line.fontB) 17f else 24f
                ink.typeface = Typeface.create(Typeface.MONOSPACE, if (line.bold) Typeface.BOLD else Typeface.NORMAL)
                ink.textSize = baseHeight * 0.83f
                ink.textScaleX = 1f
                ink.textScaleX = baseWidth / ink.measureText("M")
                canvas.save()
                canvas.translate(0f, lineTop.toFloat())
                canvas.scale(line.widthMultiple.toFloat(), line.heightMultiple.toFloat())
                line.text.forEachIndexed { column, c ->
                    if (c != ' ') canvas.drawText(c.toString(), column * baseWidth, baseHeight * 0.78f, ink)
                }
                canvas.restore()
            }
        }
        return image to bottoms
    }

    private inline fun rasterise(
        width: Int,
        height: Int,
        checkCancelled: () -> Unit,
        paintInto: (Canvas, Int, Int) -> Unit,
    ): MonoBitmap {
        val slice = 256
        val data = ByteArray(width / 8 * height)
        val bitmap = Bitmap.createBitmap(width, slice, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(width * slice)
        var top = 0
        while (top < height) {
            checkCancelled()
            val rows = minOf(slice, height - top)
            canvas.drawColor(Color.WHITE)
            canvas.save()
            canvas.translate(0f, -top.toFloat())
            paintInto(canvas, top, top + rows)
            canvas.restore()
            bitmap.getPixels(pixels, 0, width, 0, 0, width, rows)
            // A little above the midpoint keeps thin serifs from dropping out on thermal paper.
            MonoBitmap.pack(pixels, width, rows, data, top, 150)
            top += rows
        }
        bitmap.recycle()
        return MonoBitmap(width, height, data)
    }
}
