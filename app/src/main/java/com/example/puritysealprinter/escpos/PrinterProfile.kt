package com.example.puritysealprinter.escpos

/** How a document reaches the paper. */
enum class OutputMode(val title: String) {
    RASTER("Rendered graphics"),
    TEXT("Printer's own font");
}

/** What is sent before anything else. */
enum class InitStyle(val title: String) {
    ESC_AT("ESC @ (standard)"),
    YHK("ESC @ with a pause (YHK)"),
    NONE("Nothing");
}

/** How blank paper is advanced. */
enum class FeedMethod(val title: String) {
    ESC_J("ESC J (dot feed)"),
    LINE_FEED("Line feeds"),
    RASTER("Blank graphics rows");
}

enum class DensityCommand(val title: String) {
    NONE("Not supported"),
    ESC_7("ESC 7 (heat time)"),
    GS_K("GS ( K"),
    /** The CTP-500 family, which the YHK mini printers belong to. */
    GS_I("GS I F0 (YHK / CTP-500)");

    val levels: IntRange get() = if (this == GS_I) 1..25 else 1..15
}

enum class CodePage(val title: String, val escT: Int?, val charset: String) {
    CP437("CP437 (USA)", 0, "IBM437"),
    CP850("CP850 (Latin 1)", 2, "IBM850"),
    CP1252("Windows-1252", 16, "windows-1252"),
    CP866("CP866 (Cyrillic)", 17, "IBM866"),
    ASCII("Plain ASCII", null, "US-ASCII"),
    UTF8("UTF-8 (firmware dependent)", null, "UTF-8");
}

/**
 * Everything the app assumes about one printer. Nothing here is detected: it is
 * a starting preset the user can change, because printers that claim ESC/POS
 * differ in exactly these respects.
 */
data class PrinterProfile(
    val presetId: String = "generic58",
    val paperWidthMm: Int = 58,
    val printableDots: Int = 384,
    val outputMode: OutputMode = OutputMode.RASTER,
    val supportsText: Boolean = true,
    val initStyle: InitStyle = InitStyle.ESC_AT,
    val codePage: CodePage = CodePage.CP437,
    /** FS . before text, for firmware that boots in a two-byte Chinese mode. */
    val cancelKanjiMode: Boolean = false,
    /** Extra dots between lines of text. */
    val lineSpacingDots: Int = 4,
    /** How fast the app hands work to the printer. Keeps STOP effective. */
    val feedRateMmS: Int = 40,
    /** How much paper the app may run ahead of the printer. */
    val leadMm: Int = 6,
    /** Height of one graphics command; [WHOLE_SEAL] sends a seal as a single one. */
    val bandRows: Int = 24,
    /** Largest single write; cancellation is checked before each. */
    val chunkBytes: Int = 256,
    val feedMethod: FeedMethod = FeedMethod.ESC_J,
    val autoFeedMm: Int = 14,
    val cutterEnabled: Boolean = false,
    val disconnectOnStop: Boolean = false,
    /** 0 asks the printer by service record; otherwise a fixed RFCOMM channel. */
    val rfcommChannel: Int = 0,
    val densityCommand: DensityCommand = DensityCommand.NONE,
    /** Within [DensityCommand.levels]. */
    val density: Int = 8,
    val speedSupported: Boolean = false,
    /** GS ( K speed level, 1..9 */
    val speedLevel: Int = 5,
    val rotate180: Boolean = false,
) {
    val dotsPerMm: Int get() = 8

    /** The values clamped to what the builders can safely use. */
    fun sanitised(): PrinterProfile = copy(
        printableDots = (printableDots.coerceIn(96, 832) / 8) * 8,
        lineSpacingDots = lineSpacingDots.coerceIn(0, 40),
        feedRateMmS = feedRateMmS.coerceIn(5, 200),
        leadMm = leadMm.coerceIn(1, 60),
        bandRows = bandRows.coerceIn(WHOLE_SEAL, 128),
        chunkBytes = chunkBytes.coerceIn(32, 4096),
        autoFeedMm = autoFeedMm.coerceIn(0, 80),
        rfcommChannel = rfcommChannel.coerceIn(0, 30),
        density = density.coerceIn(densityCommand.levels),
        speedLevel = speedLevel.coerceIn(1, 9),
        outputMode = if (supportsText) outputMode else OutputMode.RASTER,
    )

    companion object {
        const val WHOLE_SEAL = 0
    }
}

object Presets {
    data class Preset(val id: String, val title: String, val note: String, val profile: PrinterProfile)

    val all: List<Preset> = listOf(
        Preset(
            "generic58", "Generic ESC/POS, 58 mm",
            "384 dots. Graphics by GS v 0, or the printer's own font.",
            PrinterProfile(presetId = "generic58"),
        ),
        Preset(
            "mtp2", "MTP-II portable, 58 mm",
            "Generic ESC/POS with the Chinese character mode switched off.",
            PrinterProfile(presetId = "mtp2", cancelKanjiMode = true),
        ),
        Preset(
            "generic80", "Generic ESC/POS, 80 mm",
            "576 dots. Enable the cutter only if the printer has one.",
            PrinterProfile(presetId = "generic80", paperWidthMm = 80, printableDots = 576),
        ),
        Preset(
            "yhk", "YHK / WalkPrint mini printer",
            "384 dots, graphics only. Low density, one graphics command per seal.",
            PrinterProfile(
                presetId = "yhk", supportsText = false, initStyle = InitStyle.YHK,
                codePage = CodePage.ASCII, feedMethod = FeedMethod.RASTER,
                feedRateMmS = 25, leadMm = 4, autoFeedMm = 4,
                densityCommand = DensityCommand.GS_I, density = 12, bandRows = PrinterProfile.WHOLE_SEAL,
                // A new connection clears a half-sent picture; staying connected would not.
                disconnectOnStop = true,
            ),
        ),
        Preset(
            "raster", "Graphics-only (GS v 0)",
            "For printers that print images but not text commands.",
            PrinterProfile(presetId = "raster", supportsText = false, feedMethod = FeedMethod.RASTER),
        ),
    )

    fun byId(id: String): Preset = all.firstOrNull { it.id == id } ?: all.first()

    /** A first guess from the advertised name; the user can always change it. */
    fun suggestFor(name: String?): Preset {
        val upper = name.orEmpty().uppercase()
        return when {
            upper.startsWith("YHK") -> byId("yhk")
            upper.startsWith("MTP") -> byId("mtp2")
            upper.contains("80") && upper.contains("POS") -> byId("generic80")
            else -> byId("generic58")
        }
    }
}
