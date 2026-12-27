package com.example.puritysealprinter.format

enum class FontSize(val title: String, val dots: Int) {
    TINY("Tiny", 16),
    SMALL("Small", 20),
    NORMAL("Normal", 24),
    LARGE("Large", 32),
    EXTRA_LARGE("Extra Large", 44),
    CUSTOM("Custom", 0);

    companion object {
        fun byName(name: String?): FontSize = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

/** Faces for rendered graphics. The printer's own font ignores this. */
enum class SealTypeface(val title: String) {
    CALIBAN("Caliban Angelus"),
    SERIF("Imperial serif"),
    SANS("Munitorum sans"),
    MONO("Cogitator mono");

    companion object {
        fun byName(name: String?): SealTypeface = entries.firstOrNull { it.name == name } ?: CALIBAN
    }
}

data class PrintStyle(
    val fontSize: FontSize = FontSize.NORMAL,
    /** Rendered graphics, custom size: glyph height in dots. */
    val customDots: Int = 28,
    /** Printer font, custom size: GS ! multipliers, 1..8. */
    val customWidthMultiple: Int = 1,
    val customHeightMultiple: Int = 1,
    val bold: Boolean = false,
    val condensed: Boolean = false,
    val doubleHeight: Boolean = false,
    val doubleWidth: Boolean = false,
    val allCaps: Boolean = false,
    val typeface: SealTypeface = SealTypeface.CALIBAN,
    /** Width of the seal strip in millimetres; 0 uses the full printable width. */
    val stripWidthMm: Int = 0,
    /** Lines down both sides of the strip to cut along. */
    val cutGuides: Boolean = false,
)
