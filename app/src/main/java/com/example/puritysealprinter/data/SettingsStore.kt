package com.example.puritysealprinter.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.puritysealprinter.escpos.CodePage
import com.example.puritysealprinter.escpos.DensityCommand
import com.example.puritysealprinter.escpos.FeedMethod
import com.example.puritysealprinter.escpos.InitStyle
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.format.FontSize
import com.example.puritysealprinter.format.PrintStyle
import com.example.puritysealprinter.format.SealTypeface
import com.example.puritysealprinter.generator.Category
import com.example.puritysealprinter.generator.Emblem
import com.example.puritysealprinter.generator.GenerationRequest
import com.example.puritysealprinter.generator.LengthPreset
import com.example.puritysealprinter.generator.Role
import com.example.puritysealprinter.generator.TextFormat
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** The document on the workbench, kept across restarts. */
data class Draft(
    val markup: String = "",
    /** The recipe that produced it; null for text written or loaded by hand. */
    val request: GenerationRequest? = null,
    /** The text the generator produced, for "restore generated version". */
    val generated: String = "",
    val edited: Boolean = false,
    val locked: Boolean = false,
    /** Library row holding this text, if any. */
    val libraryId: Long? = null,
)

data class AppSettings(
    val printerAddress: String? = null,
    val printerName: String? = null,
    val autoConnect: Boolean = true,
    /** Profiles by printer address; [DEFAULT_PROFILE] is used before one is chosen. */
    val profiles: Map<String, PrinterProfile> = emptyMap(),
    /** Code of the language new seals are written in. */
    val language: String = "la",
    /** [Emblem.AUTO], [Emblem.NONE] or an emblem id, for new seals. */
    val emblem: String = Emblem.AUTO,
    val category: Category = Category.GENERAL,
    val format: TextFormat = TextFormat.HEADER,
    val length: LengthPreset = LengthPreset.MEDIUM,
    val customChars: Int = 500,
    val customMillimetres: Int = 150,
    val customByLength: Boolean = false,
    val style: PrintStyle = PrintStyle(),
    /** On-screen width of the preview strip as a fraction of the screen. */
    val previewScale: Float = 0.8f,
    val printerPreview: Boolean = true,
    val favouriteCategories: Set<Category> = emptySet(),
    val randomFromFavourites: Boolean = false,
    val sealNumbers: Boolean = true,
    val draft: Draft = Draft(),
) {
    fun profileFor(address: String?): PrinterProfile =
        profiles[address ?: DEFAULT_PROFILE] ?: profiles[DEFAULT_PROFILE] ?: PrinterProfile()

    val profile: PrinterProfile get() = profileFor(printerAddress)

    companion object {
        const val DEFAULT_PROFILE = "default"
    }
}

private val Context.dataStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** The whole of [AppSettings] as one JSON string. */
class SettingsStore(private val context: Context) {
    private val key: Preferences.Key<String> = stringPreferencesKey("settings")

    suspend fun load(): AppSettings {
        val text = runCatching { context.dataStore.data.first()[key] }.getOrNull() ?: return AppSettings()
        return runCatching { decode(JSONObject(text)) }.getOrDefault(AppSettings())
    }

    suspend fun save(settings: AppSettings) {
        val text = encode(settings).toString()
        context.dataStore.edit { it[key] = text }
    }

    private fun encode(s: AppSettings) = JSONObject().apply {
        put("printerAddress", s.printerAddress ?: JSONObject.NULL)
        put("printerName", s.printerName ?: JSONObject.NULL)
        put("autoConnect", s.autoConnect)
        put("profiles", JSONObject().apply { s.profiles.forEach { (k, v) -> put(k, encodeProfile(v)) } })
        put("language", s.language)
        put("emblem", s.emblem)
        put("category", s.category.name)
        put("format", s.format.name)
        put("length", s.length.name)
        put("customChars", s.customChars)
        put("customMillimetres", s.customMillimetres)
        put("customByLength", s.customByLength)
        put("style", encodeStyle(s.style))
        put("previewScale", s.previewScale.toDouble())
        put("printerPreview", s.printerPreview)
        put("favouriteCategories", JSONArray(s.favouriteCategories.map { it.name }))
        put("randomFromFavourites", s.randomFromFavourites)
        put("sealNumbers", s.sealNumbers)
        put("draft", encodeDraft(s.draft))
    }

    private fun decode(j: JSONObject): AppSettings {
        val d = AppSettings()
        val profiles = j.optJSONObject("profiles")
        val favourites = j.optJSONArray("favouriteCategories")
        return AppSettings(
            printerAddress = j.stringOrNull("printerAddress"),
            printerName = j.stringOrNull("printerName"),
            autoConnect = j.optBoolean("autoConnect", d.autoConnect),
            profiles = profiles?.keys()?.asSequence()?.associateWith { decodeProfile(profiles.getJSONObject(it)) }
                ?: emptyMap(),
            language = j.optString("language", d.language),
            emblem = j.optString("emblem", d.emblem),
            category = Category.byName(j.stringOrNull("category")),
            format = TextFormat.byName(j.stringOrNull("format")),
            length = LengthPreset.byName(j.stringOrNull("length")),
            customChars = j.optInt("customChars", d.customChars),
            customMillimetres = j.optInt("customMillimetres", d.customMillimetres),
            customByLength = j.optBoolean("customByLength", d.customByLength),
            style = j.optJSONObject("style")?.let { decodeStyle(it) } ?: d.style,
            previewScale = j.optDouble("previewScale", d.previewScale.toDouble()).toFloat(),
            printerPreview = j.optBoolean("printerPreview", d.printerPreview),
            favouriteCategories = (0 until (favourites?.length() ?: 0))
                .map { Category.byName(favourites!!.getString(it)) }.toSet(),
            randomFromFavourites = j.optBoolean("randomFromFavourites", d.randomFromFavourites),
            sealNumbers = j.optBoolean("sealNumbers", d.sealNumbers),
            draft = j.optJSONObject("draft")?.let { decodeDraft(it) } ?: d.draft,
        )
    }

    private fun JSONObject.stringOrNull(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotEmpty() }

    private inline fun <reified E : Enum<E>> JSONObject.enumOr(name: String, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == optString(name) } ?: fallback

    private fun encodeProfile(p: PrinterProfile) = JSONObject().apply {
        put("presetId", p.presetId)
        put("paperWidthMm", p.paperWidthMm)
        put("printableDots", p.printableDots)
        put("outputMode", p.outputMode.name)
        put("supportsText", p.supportsText)
        put("initStyle", p.initStyle.name)
        put("codePage", p.codePage.name)
        put("cancelKanjiMode", p.cancelKanjiMode)
        put("lineSpacingDots", p.lineSpacingDots)
        put("feedRateMmS", p.feedRateMmS)
        put("leadMm", p.leadMm)
        put("bandRows", p.bandRows)
        put("chunkBytes", p.chunkBytes)
        put("feedMethod", p.feedMethod.name)
        put("autoFeedMm", p.autoFeedMm)
        put("cutterEnabled", p.cutterEnabled)
        put("disconnectOnStop", p.disconnectOnStop)
        put("rfcommChannel", p.rfcommChannel)
        put("densityCommand", p.densityCommand.name)
        put("density", p.density)
        put("speedSupported", p.speedSupported)
        put("speedLevel", p.speedLevel)
        put("rotate180", p.rotate180)
    }

    private fun decodeProfile(j: JSONObject): PrinterProfile {
        val d = PrinterProfile()
        return PrinterProfile(
            presetId = j.optString("presetId", d.presetId),
            paperWidthMm = j.optInt("paperWidthMm", d.paperWidthMm),
            printableDots = j.optInt("printableDots", d.printableDots),
            outputMode = j.enumOr("outputMode", OutputMode.RASTER),
            supportsText = j.optBoolean("supportsText", d.supportsText),
            initStyle = j.enumOr("initStyle", InitStyle.ESC_AT),
            codePage = j.enumOr("codePage", CodePage.CP437),
            cancelKanjiMode = j.optBoolean("cancelKanjiMode", d.cancelKanjiMode),
            lineSpacingDots = j.optInt("lineSpacingDots", d.lineSpacingDots),
            feedRateMmS = j.optInt("feedRateMmS", d.feedRateMmS),
            leadMm = j.optInt("leadMm", d.leadMm),
            bandRows = j.optInt("bandRows", d.bandRows),
            chunkBytes = j.optInt("chunkBytes", d.chunkBytes),
            feedMethod = j.enumOr("feedMethod", FeedMethod.ESC_J),
            autoFeedMm = j.optInt("autoFeedMm", d.autoFeedMm),
            cutterEnabled = j.optBoolean("cutterEnabled", false),
            disconnectOnStop = j.optBoolean("disconnectOnStop", d.disconnectOnStop),
            rfcommChannel = j.optInt("rfcommChannel", d.rfcommChannel),
            densityCommand = j.enumOr("densityCommand", DensityCommand.NONE),
            density = j.optInt("density", d.density),
            speedSupported = j.optBoolean("speedSupported", d.speedSupported),
            speedLevel = j.optInt("speedLevel", d.speedLevel),
            rotate180 = j.optBoolean("rotate180", d.rotate180),
        ).sanitised()
    }

    private fun encodeStyle(s: PrintStyle) = JSONObject().apply {
        put("fontSize", s.fontSize.name)
        put("customDots", s.customDots)
        put("customWidthMultiple", s.customWidthMultiple)
        put("customHeightMultiple", s.customHeightMultiple)
        put("bold", s.bold)
        put("condensed", s.condensed)
        put("doubleHeight", s.doubleHeight)
        put("doubleWidth", s.doubleWidth)
        put("allCaps", s.allCaps)
        put("typeface", s.typeface.name)
        put("stripWidthMm", s.stripWidthMm)
        put("cutGuides", s.cutGuides)
    }

    private fun decodeStyle(j: JSONObject): PrintStyle {
        val d = PrintStyle()
        return PrintStyle(
            fontSize = FontSize.byName(j.optString("fontSize")),
            customDots = j.optInt("customDots", d.customDots),
            customWidthMultiple = j.optInt("customWidthMultiple", d.customWidthMultiple),
            customHeightMultiple = j.optInt("customHeightMultiple", d.customHeightMultiple),
            bold = j.optBoolean("bold", d.bold),
            condensed = j.optBoolean("condensed", d.condensed),
            doubleHeight = j.optBoolean("doubleHeight", d.doubleHeight),
            doubleWidth = j.optBoolean("doubleWidth", d.doubleWidth),
            allCaps = j.optBoolean("allCaps", d.allCaps),
            typeface = SealTypeface.byName(j.optString("typeface")),
            stripWidthMm = j.optInt("stripWidthMm", d.stripWidthMm),
            cutGuides = j.optBoolean("cutGuides", d.cutGuides),
        )
    }

    private fun encodeDraft(d: Draft) = JSONObject().apply {
        put("markup", d.markup)
        put("generated", d.generated)
        put("edited", d.edited)
        put("locked", d.locked)
        put("libraryId", d.libraryId ?: JSONObject.NULL)
        d.request?.let { put("request", encodeRequest(it)) }
    }

    private fun decodeDraft(j: JSONObject) = Draft(
        markup = j.optString("markup"),
        generated = j.optString("generated"),
        edited = j.optBoolean("edited"),
        locked = j.optBoolean("locked"),
        libraryId = if (j.isNull("libraryId")) null else j.optLong("libraryId"),
        request = j.optJSONObject("request")?.let { decodeRequest(it) },
    )

    private fun encodeRequest(r: GenerationRequest) = JSONObject().apply {
        put("category", r.category.name)
        put("format", r.format.name)
        put("targetChars", r.targetChars)
        put("seed", r.seed)
        put("rerolls", JSONArray(r.rerolls.map { it.name }))
        put("sealNumber", r.sealNumber)
        put("language", r.language)
        put("emblem", r.emblem)
    }

    private fun decodeRequest(j: JSONObject): GenerationRequest {
        val rerolls = j.optJSONArray("rerolls")
        return GenerationRequest(
            category = Category.byName(j.optString("category")),
            format = TextFormat.byName(j.optString("format")),
            targetChars = j.optInt("targetChars", 340),
            seed = j.optLong("seed"),
            rerolls = (0 until (rerolls?.length() ?: 0)).mapNotNull { i ->
                Role.entries.firstOrNull { it.name == rerolls!!.getString(i) }
            },
            sealNumber = j.optBoolean("sealNumber", true),
            language = j.optString("language", "en"),
            emblem = j.optString("emblem", Emblem.NONE),
        )
    }
}
