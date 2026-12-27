package com.example.puritysealprinter.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.puritysealprinter.bluetooth.Link
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.format.FontSize
import com.example.puritysealprinter.format.MonoBitmap
import com.example.puritysealprinter.format.SealTypeface
import com.example.puritysealprinter.generator.Category
import com.example.puritysealprinter.generator.Emblem
import com.example.puritysealprinter.generator.Languages
import com.example.puritysealprinter.generator.LengthPreset
import com.example.puritysealprinter.generator.Markup
import com.example.puritysealprinter.generator.TextFormat
import com.example.puritysealprinter.generator.title
import com.example.puritysealprinter.print.PrintState
import kotlin.math.roundToInt

private const val TILE_ROWS = 400

fun copyToClipboard(context: Context, markup: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Purity seal", Markup.plainText(markup)))
}

/** The word shown for the printer at any moment. */
fun statusOf(link: Link, scanning: Boolean, print: PrintState): Pair<String, Color> = when {
    print is PrintState.Cancelling -> "CANCELLING" to Imperial.Alarm
    print is PrintState.Printing -> "PRINTING" to Imperial.Gold
    link is Link.Connecting -> "CONNECTING" to Imperial.Gold
    scanning -> "SCANNING" to Imperial.Parchment
    print is PrintState.Failed -> "ERROR" to Imperial.Alarm
    link is Link.Connected -> "CONNECTED" to Imperial.Verdant
    link is Link.Failed -> "ERROR" to Imperial.Alarm
    else -> "DISCONNECTED" to Imperial.Faded
}

@Composable
fun SealScreen(
    vm: SealViewModel,
    ui: UiState,
    link: Link,
    scanning: Boolean,
    print: PrintState,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var typography by rememberSaveable { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxWidth()) {
        item(key = "status") { StatusCard(vm, ui, link, scanning, print, onReconnect) }
        item(key = "config") { ConfigPanel(vm, ui) }
        item(key = "type") { TypographyPanel(vm, ui, typography) { typography = !typography } }
        item(key = "previewHead") { PreviewHeader(vm, ui) }
        if (ui.settings.printerPreview) printerPreview(ui) else readablePreview(ui)
        item(key = "document") { DocumentPanel(vm, ui) }
        item(key = "end") { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatusCard(
    vm: SealViewModel,
    ui: UiState,
    link: Link,
    scanning: Boolean,
    print: PrintState,
    onReconnect: () -> Unit,
) {
    val (word, colour) = statusOf(link, scanning, print)
    Panel(title = null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(10.dp).height(36.dp).background(colour))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable { vm.select(Tab.PRINTER) }) {
                Text(word, color = colour, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Hint(ui.settings.printerName ?: "No printer chosen")
            }
            if (link is Link.Connected || link is Link.Connecting) {
                SmallButton("Printer") { vm.select(Tab.PRINTER) }
            } else if (ui.settings.printerAddress != null) {
                SmallButton("Reconnect", onClick = onReconnect)
            } else {
                SmallButton("Choose") { vm.select(Tab.PRINTER) }
            }
        }
        if (link is Link.Failed) Text(link.message, color = Imperial.Alarm)
        if (link is Link.Disconnected && link.reason != null) Text(link.reason, color = Imperial.Alarm)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfigPanel(vm: SealViewModel, ui: UiState) {
    val s = ui.settings
    Panel("Seal configuration") {
        Picker(
            "Category", s.category, Category.entries.toList(),
            text = { "${it.letter}. ${it.title}" + if (it in s.favouriteCategories) "  ★" else "" },
            detail = { it.purpose },
        ) { choice -> vm.change { it.copy(category = choice) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Random category") { vm.randomCategoryAndGenerate() }
            SmallButton("Random seal") { vm.randomSeal() }
            SmallButton("Randomize all") { vm.randomizeEverything() }
            SmallButton(if (s.category in s.favouriteCategories) "★ Favourite" else "☆ Favourite") {
                vm.toggleFavouriteCategory(s.category)
            }
        }
        if (s.favouriteCategories.isNotEmpty()) {
            Toggle("Randomize only from favourite categories", s.randomFromFavourites) { on ->
                vm.change { it.copy(randomFromFavourites = on) }
            }
        }
        Picker("Text format", s.format, TextFormat.entries.toList(), text = { it.title }) { choice ->
            vm.change { it.copy(format = choice) }
        }
        Text("Language")
        Chips(Languages.available, Languages.get(s.language), { it.title }) { pack ->
            vm.change { it.copy(language = pack.code) }
        }
        val emblems = listOf(Emblem.AUTO, Emblem.NONE) + Emblem.entries.map { it.id }
        Picker(
            "Emblem", s.emblem, emblems,
            text = { id ->
                when (id) {
                    Emblem.AUTO -> "Automatic"
                    Emblem.NONE -> "None"
                    else -> Emblem.byId(id)?.title ?: id
                }
            },
            detail = { id ->
                when (id) {
                    Emblem.AUTO -> "The one that fits the category, and the signer's badge"
                    Emblem.NONE -> "Text only"
                    else -> Emblem.byId(id)?.meaning.orEmpty()
                }
            },
        ) { choice -> vm.change { it.copy(emblem = choice) } }
        Text("Text length")
        Chips(LengthPreset.entries.toList(), s.length, { it.title }) { choice -> vm.change { it.copy(length = choice) } }
        if (s.length == LengthPreset.CUSTOM) {
            Chips(listOf(false, true), s.customByLength, { if (it) "Paper length" else "Characters" }) { byLength ->
                vm.change { it.copy(customByLength = byLength) }
            }
            if (s.customByLength) {
                NumberSlider("Approximate length", s.customMillimetres, 30..600, "mm", 30..1500) { mm ->
                    vm.change { it.copy(customMillimetres = mm) }
                }
            } else {
                NumberSlider("Characters", s.customChars, 60..2500, "", 40..6000) { chars ->
                    vm.change { it.copy(customChars = chars) }
                }
            }
        }
        Toggle("Number designated seals", s.sealNumbers) { on -> vm.change { it.copy(sealNumbers = on) } }
        Hint("Category, language, emblem, format and length apply the next time you press Generate.")
    }
}

@Composable
private fun TypographyPanel(vm: SealViewModel, ui: UiState, open: Boolean, onToggle: () -> Unit) {
    val style = ui.style
    val textMode = ui.profile.outputMode == OutputMode.TEXT
    Panel(title = null) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TYPOGRAPHY", color = Imperial.Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Hint("${style.fontSize.title}, ${ui.profile.outputMode.title.lowercase()}")
            }
            Text(if (open) "▲" else "▼", color = Imperial.Gold)
        }
        if (!open) return@Panel

        if (ui.profile.supportsText) {
            Text("Font mode")
            Chips(OutputMode.entries.toList(), ui.profile.outputMode, { it.title }) { mode ->
                vm.changeProfile { it.copy(outputMode = mode) }
            }
        } else {
            Hint("This printer profile prints graphics only, so the text is always rendered by the app.")
        }

        Text("Font size")
        Chips(FontSize.entries.toList(), style.fontSize, { it.title }) { size -> vm.changeStyle { it.copy(fontSize = size) } }
        if (textMode) {
            Hint(
                "The printer's font has few sizes: Tiny and Small both use the small font B, Large is double " +
                    "height and Extra Large is double height and width.",
            )
        }
        if (style.fontSize == FontSize.CUSTOM) {
            if (textMode) {
                NumberSlider("Width multiple", style.customWidthMultiple, 1..8) { v ->
                    vm.changeStyle { it.copy(customWidthMultiple = v) }
                }
                NumberSlider("Height multiple", style.customHeightMultiple, 1..8) { v ->
                    vm.changeStyle { it.copy(customHeightMultiple = v) }
                }
            } else {
                NumberSlider("Glyph height", style.customDots, 10..96, "dots, 8 per mm") { v ->
                    vm.changeStyle { it.copy(customDots = v) }
                }
            }
        }

        if (!textMode) {
            Picker("Typeface", style.typeface, SealTypeface.entries.toList(), text = { it.title }) { face ->
                vm.changeStyle { it.copy(typeface = face) }
            }
        }
        Toggle("Condensed", style.condensed) { on -> vm.changeStyle { it.copy(condensed = on) } }
        Toggle("Bold", style.bold) { on -> vm.changeStyle { it.copy(bold = on) } }
        Toggle("Double height", style.doubleHeight) { on -> vm.changeStyle { it.copy(doubleHeight = on) } }
        Toggle("Double width", style.doubleWidth) { on -> vm.changeStyle { it.copy(doubleWidth = on) } }
        Toggle("All capitals", style.allCaps) { on -> vm.changeStyle { it.copy(allCaps = on) } }

        val widest = ui.profile.printableDots / ui.profile.dotsPerMm
        Toggle("Narrow strip", style.stripWidthMm > 0, "For miniatures and small props") { on ->
            vm.changeStyle { it.copy(stripWidthMm = if (on) 16 else 0) }
        }
        if (style.stripWidthMm > 0) {
            NumberSlider("Strip width", style.stripWidthMm.coerceAtMost(widest), 8..widest, "mm") { mm ->
                vm.changeStyle { it.copy(stripWidthMm = mm) }
            }
        }
        Toggle("Cut guides", style.cutGuides, "Dashed lines down both sides of the strip") { on ->
            vm.changeStyle { it.copy(cutGuides = on) }
        }
    }
}

@Composable
private fun PreviewHeader(vm: SealViewModel, ui: UiState) {
    val s = ui.settings
    Panel("Preview") {
        Chips(listOf(true, false), s.printerPreview, { if (it) "Printer output" else "Readable" }) { printer ->
            vm.change { it.copy(printerPreview = printer) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("Zoom")
            Spacer(Modifier.width(8.dp))
            Slider(
                value = s.previewScale,
                onValueChange = { v -> vm.change { it.copy(previewScale = v) } },
                valueRange = 0.35f..1f,
                modifier = Modifier.weight(1f),
            )
        }
        val preview = ui.preview
        if (preview != null) {
            val document = preview.document
            val profile = preview.profile
            val feed = profile.autoFeedMm
            val paper = document.lengthMm(profile) + feed
            val seconds = (paper / profile.feedRateMmS).roundToInt().coerceAtLeast(1)
            Text(
                "≈ ${paper.roundToInt()} mm paper  •  ${document.lineCount} lines  •  " +
                    "${document.characters} characters  •  ≈ $seconds s",
                color = Imperial.Parchment,
            )
            document.warnings.forEach { Text(it, color = Imperial.Alarm) }
            if (s.printerPreview && document.mode == OutputMode.TEXT) {
                Hint("Placement and wrapping are exact. The letter shapes are the printer's own.")
            }
        }
        ui.previewError?.let { Text(it, color = Imperial.Alarm) }
        if (ui.generating) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Hint("The scribes are writing...")
            }
        }
        if (Markup.isEmpty(ui.draft.markup)) Hint("The page is blank. Press Generate, or open the editor and write.")
    }
}

private fun tile(image: MonoBitmap, top: Int, rows: Int): Bitmap {
    val pixels = IntArray(image.width * rows)
    val paper = 0xFFF6F2E8.toInt()
    val ink = 0xFF14100A.toInt()
    for (y in 0 until rows) {
        for (x in 0 until image.width) pixels[y * image.width + x] = if (image.isBlack(x, top + y)) ink else paper
    }
    return Bitmap.createBitmap(pixels, image.width, rows, Bitmap.Config.ARGB_8888)
}

/** A strip of paper of the profile's width, with the printable area where it falls. */
@Composable
fun PaperSlice(scale: Float, printableFraction: Float, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.fillMaxWidth(scale).background(Imperial.Paper), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxWidth(printableFraction)) { content() }
        }
    }
}

private fun LazyListScope.printerPreview(ui: UiState) {
    val preview = ui.preview ?: return
    val image = preview.document.image
    val profile = preview.profile
    val printable = (profile.printableDots.toFloat() / profile.dotsPerMm / profile.paperWidthMm).coerceIn(0.3f, 1f)
    val scale = ui.settings.previewScale
    val tiles = (image.height + TILE_ROWS - 1) / TILE_ROWS

    item(key = "paperTop") { PaperSlice(scale, printable) { Spacer(Modifier.height(10.dp)) } }
    items(tiles) { index ->
        val top = index * TILE_ROWS
        val rows = minOf(TILE_ROWS, image.height - top)
        val bitmap = remember(image, index) { tile(image, top, rows).asImageBitmap() }
        PaperSlice(scale, printable) {
            Image(
                bitmap = bitmap,
                contentDescription = if (index == 0) "Printer output preview" else null,
                modifier = Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / rows),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.Medium,
            )
        }
    }
    item(key = "paperEnd") { PaperSlice(scale, printable) { Spacer(Modifier.height(18.dp)) } }
}

private fun LazyListScope.readablePreview(ui: UiState) {
    val blocks = Markup.parse(ui.draft.markup)
    val scale = ui.settings.previewScale
    val caps = ui.style.allCaps
    item(key = "readTop") { PaperSlice(scale, 0.9f) { Spacer(Modifier.height(12.dp)) } }
    items(blocks.size) { index ->
        val block = blocks[index]
        PaperSlice(scale, 0.9f) {
            when (block.kind) {
                Markup.Kind.BLANK -> Spacer(Modifier.height(10.dp))
                Markup.Kind.DIVIDER -> Text(
                    "— ◆ —", Modifier.fillMaxWidth(), color = Imperial.Wax, textAlign = TextAlign.Center,
                )
                Markup.Kind.EMBLEM, Markup.Kind.SMALL_EMBLEM -> Text(
                    Emblem.byId(block.text)?.glyph.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    color = Imperial.Ink,
                    fontFamily = SealFont,
                    fontSize = if (block.kind == Markup.Kind.EMBLEM) 56.sp else 34.sp,
                    textAlign = TextAlign.Center,
                )
                else -> Text(
                    if (caps || block.kind == Markup.Kind.HEADING) block.text.uppercase() else block.text,
                    modifier = Modifier.fillMaxWidth(),
                    color = Imperial.Ink,
                    fontFamily = FontFamily.Serif,
                    fontSize = if (block.kind == Markup.Kind.HEADING) 17.sp else 15.sp,
                    fontWeight = if (block.kind == Markup.Kind.HEADING) FontWeight.Bold else FontWeight.Normal,
                    textAlign = if (block.kind == Markup.Kind.BODY) TextAlign.Start else TextAlign.Center,
                )
            }
        }
    }
    item(key = "readEnd") { PaperSlice(scale, 0.9f) { Spacer(Modifier.height(18.dp)) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentPanel(vm: SealViewModel, ui: UiState) {
    val context = LocalContext.current
    val draft = ui.draft
    var seedEntry by remember { mutableStateOf<String?>(null) }
    Panel("This document") {
        draft.request?.let {
            Hint("Seed ${it.seed}" + (if (draft.edited) "  •  edited by hand" else "") + if (draft.locked) "  •  locked" else "")
        } ?: Hint(if (draft.locked) "Locked" else "Written by hand or loaded from the library")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Edit text") { vm.openEditor() }
            SmallButton("Another version") { vm.anotherVersion() }
            SmallButton(if (draft.locked) "Unlock text" else "Lock text") { vm.toggleLock() }
            SmallButton("Copy") {
                copyToClipboard(context, draft.markup)
                vm.say("Text copied.")
            }
            SmallButton("Save") { vm.save() }
            SmallButton("★ Favourite") { vm.favouriteCurrent() }
            SmallButton("Add to batch") { vm.addCurrentToBatch() }
            SmallButton("Use a seed") { seedEntry = if (seedEntry == null) "" else null }
        }
        seedEntry?.let { seed ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = seed,
                    onValueChange = { typed -> seedEntry = typed.filter { it.isDigit() }.take(12) },
                    label = { Text("Seed") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SmallButton("Generate", enabled = seed.isNotEmpty()) {
                    seed.toLongOrNull()?.let { vm.generateFromSeed(it) }
                    seedEntry = null
                }
            }
            Hint("The same seed with the same category, format and length writes the same seal.")
        }
        if (draft.request != null && !draft.edited) {
            val roles = remember(draft.request) { vm.sections() }
            HorizontalDivider()
            Text("Rewrite one section")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                roles.forEach { role -> SmallButton(role.title) { vm.regenerateSection(role) } }
            }
        }
    }
}
