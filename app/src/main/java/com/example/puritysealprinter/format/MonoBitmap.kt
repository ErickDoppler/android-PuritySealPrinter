package com.example.puritysealprinter.format

/**
 * One bit per dot, rows of [bytesPerRow] bytes, most significant bit leftmost,
 * 1 is black. This is exactly the payload of GS v 0.
 */
class MonoBitmap(val width: Int, val height: Int, val data: ByteArray) {
    val bytesPerRow: Int = width / 8

    init {
        require(width > 0 && width % 8 == 0) { "width must be a multiple of 8" }
        require(data.size == bytesPerRow * height) { "data does not match the size" }
    }

    fun isBlack(x: Int, y: Int): Boolean =
        data[y * bytesPerRow + x / 8].toInt() and (0x80 ushr (x % 8)) != 0

    fun isBlankRow(y: Int): Boolean {
        for (i in y * bytesPerRow until (y + 1) * bytesPerRow) if (data[i] != 0.toByte()) return false
        return true
    }

    /** Turned half a turn, for printers whose paper leaves head first. */
    fun rotated180(): MonoBitmap {
        val out = ByteArray(data.size)
        for (i in data.indices) {
            out[data.size - 1 - i] = (Integer.reverse(data[i].toInt() and 0xFF) ushr 24).toByte()
        }
        return MonoBitmap(width, height, out)
    }

    companion object {
        fun blank(width: Int, height: Int) = MonoBitmap(width, height, ByteArray(width / 8 * height))

        /** Packs ARGB pixels, treating anything darker than [threshold] as ink. */
        fun pack(pixels: IntArray, width: Int, height: Int, into: ByteArray, firstRow: Int, threshold: Int) {
            val bytesPerRow = width / 8
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val p = pixels[y * width + x]
                    val luma = ((p shr 16 and 0xFF) * 299 + (p shr 8 and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
                    if (luma < threshold) {
                        val index = (firstRow + y) * bytesPerRow + x / 8
                        into[index] = (into[index].toInt() or (0x80 ushr (x % 8))).toByte()
                    }
                }
            }
        }
    }
}
