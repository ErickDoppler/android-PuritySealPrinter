package com.example.puritysealprinter.escpos

/** Requests that make a printer talk without moving its paper. */
object StatusQueries {
    data class Query(val label: String, val command: ByteArray)

    fun forProfile(profile: PrinterProfile): List<Query> =
        if (profile.initStyle == InitStyle.YHK) {
            listOf(
                Query("Status", byteArrayOf(0x1E, 0x47, 0x03)),
                Query("Product", byteArrayOf(0x1D, 0x67, 0x69)),
                Query("Serial", byteArrayOf(0x1D, 0x67, 0x39)),
            )
        } else {
            listOf(
                // DLE EOT 1 and 4: printer and paper status. GS I 67: model name.
                Query("Status", byteArrayOf(0x10, 0x04, 0x01)),
                Query("Paper", byteArrayOf(0x10, 0x04, 0x04)),
                Query("Model", byteArrayOf(0x1D, 0x49, 67)),
            )
        }

    /** Printable replies as text, anything else as hex, so nothing is guessed at. */
    fun describe(reply: ByteArray): String {
        if (reply.isEmpty()) return "no reply"
        val text = reply.all { it == 0.toByte() || it == 10.toByte() || it == 13.toByte() || it in 32..126 }
        return if (text) reply.filter { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII).trim()
        else reply.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
    }

    private val voltage = Regex("VOLT=(\\d+)\\s*mv", RegexOption.IGNORE_CASE)

    /** Battery millivolts, when a reply carries them. */
    fun millivolts(reply: String): Int? = voltage.find(reply)?.groupValues?.get(1)?.toIntOrNull()
}
