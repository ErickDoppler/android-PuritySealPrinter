package com.example.puritysealprinter.escpos

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer

/** The command bytes. Which of them a given printer honours is in its profile. */
object EscPos {
    private const val ESC = 0x1B
    private const val GS = 0x1D
    private const val FS = 0x1C
    const val LF: Byte = 0x0A

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    fun initialize() = bytes(ESC, '@'.code)
    /** GS I F0 n: heat level on CTP-500 family printers. Around 12-18 is normal. */
    fun densityGsI(level: Int) = bytes(GS, 'I'.code, 0xF0, level.coerceIn(1, 25))
    fun cancelKanji() = bytes(FS, '.'.code)
    fun codePage(n: Int) = bytes(ESC, 't'.code, n)
    fun font(fontB: Boolean) = bytes(ESC, 'M'.code, if (fontB) 1 else 0)
    fun bold(on: Boolean) = bytes(ESC, 'E'.code, if (on) 1 else 0)
    fun alignLeft() = bytes(ESC, 'a'.code, 0)
    fun lineSpacing(dots: Int) = bytes(ESC, '3'.code, dots.coerceIn(0, 255))

    fun size(widthMultiple: Int, heightMultiple: Int) =
        bytes(GS, '!'.code, ((widthMultiple.coerceIn(1, 8) - 1) shl 4) or (heightMultiple.coerceIn(1, 8) - 1))

    /** ESC J n: advance n dots. */
    fun feedDots(dots: Int) = bytes(ESC, 'J'.code, dots.coerceIn(0, 255))

    /** GS V 66 n: feed to the cutter and make a partial cut. */
    fun cut() = bytes(GS, 'V'.code, 66, 0)

    /** ESC 7: heating dots, heating time, heating interval. */
    fun heat(density: Int) = bytes(ESC, '7'.code, 7, 40 + density.coerceIn(1, 15) * 10, 2)

    /** GS ( K function 49: print density, -7..7 around the printer's default. */
    fun densityGsK(density: Int) = bytes(GS, '('.code, 'K'.code, 2, 0, 49, (density.coerceIn(1, 15) - 8) and 0xFF)

    /** GS ( K function 50: print speed. */
    fun speedGsK(level: Int) = bytes(GS, '('.code, 'K'.code, 2, 0, 50, level.coerceIn(1, 9))

    /** GS v 0 header for [rows] rows of [bytesPerRow] bytes. */
    fun rasterHeader(bytesPerRow: Int, rows: Int) = bytes(
        GS, 'v'.code, '0'.code, 0,
        bytesPerRow and 0xFF, (bytesPerRow shr 8) and 0xFF,
        rows and 0xFF, (rows shr 8) and 0xFF,
    )
}

object Encoding {
    data class Encoded(val text: String, val bytes: ByteArray, val replaced: Int)

    private val substitutes = mapOf(
        '\u2018' to "'", '\u2019' to "'", '\u201A' to "'", '\u201C' to "\"", '\u201D' to "\"",
        '\u201E' to "\"", '\u2013' to "-", '\u2014' to "-", '\u2212' to "-", '\u2022' to "*",
        '\u2026' to ".", '\u00A0' to " ", '\t' to " ",
    )

    /**
     * Fits [text] to a code page one character for one character, so that the
     * layout's column count still holds.
     */
    fun prepare(text: String, codePage: CodePage): Encoded {
        val charset = runCatching { Charset.forName(codePage.charset) }.getOrDefault(Charsets.US_ASCII)
        val encoder = charset.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        var replaced = 0
        val out = StringBuilder(text.length)
        for (c in text) {
            val direct = substitutes[c] ?: c.toString()
            val fitted = when {
                encoder.canEncode(direct) -> direct
                else -> {
                    // Drop the accent before giving up on the letter.
                    val plain = Normalizer.normalize(direct, Normalizer.Form.NFD)
                        .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
                    if (plain.length == 1 && encoder.canEncode(plain)) plain else {
                        replaced++
                        "?"
                    }
                }
            }
            out.append(fitted)
        }
        val buffer = charset.encode(out.toString())
        val bytes = ByteArray(buffer.remaining())
        (buffer as ByteBuffer).get(bytes)
        return Encoded(out.toString(), bytes, replaced)
    }
}
