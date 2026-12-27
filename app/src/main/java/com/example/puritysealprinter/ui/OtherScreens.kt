package com.example.puritysealprinter.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.puritysealprinter.bluetooth.Link
import com.example.puritysealprinter.bluetooth.PrinterDevice
import com.example.puritysealprinter.data.SealEntity
import com.example.puritysealprinter.escpos.CodePage
import com.example.puritysealprinter.escpos.DensityCommand
import com.example.puritysealprinter.escpos.FeedMethod
import com.example.puritysealprinter.escpos.InitStyle
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.escpos.Presets
import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.generator.Category
import com.example.puritysealprinter.generator.Emblem
import com.example.puritysealprinter.generator.LengthPreset
import com.example.puritysealprinter.generator.Markup
import com.example.puritysealprinter.print.PrintState
import kotlin.math.roundToInt

// --------------------------------------------------------------------- editor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(vm: SealViewModel, ui: UiState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallButton("Done") { vm.closeEditor() }
            SmallButton("Undo", enabled = ui.canUndo) { vm.undoEdit() }
            SmallButton("Redo", enabled = ui.canRedo) { vm.redoEdit() }
            SmallButton("Clear") { vm.clearText() }
            SmallButton("Restore", enabled = ui.draft.edited && ui.draft.generated.isNotEmpty()) { vm.restoreGenerated() }
            SmallButton("Regenerate") { vm.anotherVersion() }
            SmallButton("Save") { vm.save() }
            SmallButton("Copy") {
                copyToClipboard(context, ui.draft.markup)
                vm.say("Text copied.")
            }
        }
        Hint("# heading    = centred line    --- divider    blank line: new paragraph")
        Hint("@ emblem, @@ small emblem: " + Emblem.entries.joinToString { it.id })
        OutlinedTextField(
            value = ui.draft.markup,
            onValueChange = vm::edit,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp),
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
        )
    }
}

// ---------------------------------------------------------------------- batch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatchScreen(vm: SealViewModel, ui: UiState, print: PrintState, modifier: Modifier = Modifier) {
    var count by rememberSaveable { mutableIntStateOf(3) }
    var category by rememberSaveable { mutableStateOf(Category.RANDOM) }
    var length by rememberSaveable { mutableStateOf(LengthPreset.SHORT) }
    var expanded by rememberSaveable { mutableStateOf(-1L) }
    val profile = ui.profile
    val total = ui.batch.sumOf { it.heightDots } / profile.dotsPerMm + profile.autoFeedMm +
        maxOf(0, ui.batch.size - 1) * 6

    LazyColumn(modifier.fillMaxSize()) {
        item {
            Panel("Compose several seals") {
                NumberSlider("How many", count, 1..SealViewModel.MAX_BATCH) { count = it }
                Picker(
                    "Category", category, Category.entries.toList(),
                    text = { if (it == Category.RANDOM) "A different one each (random)" else it.title },
                ) { category = it }
                Chips(LengthPreset.entries.toList(), length, { it.title }) { length = it }
                Hint("Format and typography follow the Seal tab.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Generate seals", enabled = !ui.generating && ui.batch.size < SealViewModel.MAX_BATCH) {
                        vm.addToBatch(count, category, length)
                    }
                    SmallButton("Add current seal") { vm.addCurrentToBatch() }
                    SmallButton("Clear queue", enabled = ui.batch.isNotEmpty() && !print.isActive) { vm.clearBatch() }
                }
            }
        }
        item {
            Panel("Print queue") {
                Text(
                    if (ui.batch.isEmpty()) "The queue is empty."
                    else "${ui.batch.size} seals  •  ≈ $total mm paper",
                )
                Button(
                    onClick = { vm.printBatch() },
                    enabled = ui.batch.isNotEmpty() && !print.isActive,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("PRINT QUEUE (${ui.batch.size})") }
                Hint("STOP PRINTING cancels the whole queue.")
            }
        }
        items(ui.batch, key = { it.id }) { seal ->
            Panel(title = null) {
                Column(Modifier.fillMaxWidth().clickable { expanded = if (expanded == seal.id) -1L else seal.id }) {
                    Text("${ui.batch.indexOf(seal) + 1}. ${Markup.title(seal.markup)}", fontWeight = FontWeight.Bold)
                    Hint("${seal.category.title}  •  ≈ ${seal.heightDots / profile.dotsPerMm} mm")
                    Text(
                        Markup.plainText(seal.markup),
                        maxLines = if (expanded == seal.id) Int.MAX_VALUE else 3,
                        color = Imperial.Ink,
                        fontFamily = FontFamily.Serif,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).background(Imperial.Paper).padding(8.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Another", enabled = !print.isActive) { vm.rerollBatch(seal) }
                    SmallButton("Remove", enabled = !print.isActive) { vm.removeFromBatch(seal) }
                }
            }
        }
    }
}

// -------------------------------------------------------------------- library

private enum class Shelf(val title: String) { SAVED("Saved"), FAVOURITES("Favourites"), HISTORY("History") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(vm: SealViewModel, seals: List<SealEntity>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var shelf by rememberSaveable { mutableStateOf(Shelf.SAVED) }
    val shown = seals.filter {
        when (shelf) {
            Shelf.SAVED -> it.saved
            Shelf.FAVOURITES -> it.favourite
            Shelf.HISTORY -> true
        }
    }
    LazyColumn(modifier.fillMaxSize()) {
        item {
            Panel("Document library") {
                Chips(Shelf.entries.toList(), shelf, { it.title }) { shelf = it }
                if (shown.isEmpty()) {
                    Hint(
                        when (shelf) {
                            Shelf.SAVED -> "Nothing saved yet. Press Save on a seal to keep it here."
                            Shelf.FAVOURITES -> "No favourites yet."
                            Shelf.HISTORY -> "Every generated seal is listed here, the last 100 of them."
                        },
                    )
                }
            }
        }
        items(shown, key = { it.id }) { seal ->
            Panel(title = null) {
                Text((if (seal.favourite) "★ " else "") + seal.title, fontWeight = FontWeight.Bold)
                Hint(
                    Category.byName(seal.category).title + "  •  " +
                        DateUtils.getRelativeTimeSpanString(seal.updatedAt) +
                        (if (seal.edited) "  •  edited" else ""),
                )
                Text(Markup.plainText(seal.text), maxLines = 3, fontFamily = FontFamily.Serif, color = Imperial.Parchment)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Load") { vm.load(seal) }
                    SmallButton(if (seal.favourite) "Unfavourite" else "★ Favourite") {
                        vm.setFavourite(seal, !seal.favourite)
                    }
                    SmallButton("Copy") {
                        copyToClipboard(context, seal.text)
                        vm.say("Text copied.")
                    }
                    SmallButton("Delete") { vm.delete(seal) }
                }
            }
        }
    }
}

// -------------------------------------------------------------------- printer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrinterScreen(
    vm: SealViewModel,
    ui: UiState,
    link: Link,
    scanning: Boolean,
    devices: List<PrinterDevice>,
    bluetoothOn: Boolean,
    print: PrintState,
    onScan: () -> Unit,
    onConnect: (PrinterDevice) -> Unit,
    onReconnect: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onShowPaired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = ui.profile
    val settings = ui.settings
    val (word, colour) = statusOf(link, scanning, print)
    var advanced by rememberSaveable { mutableStateOf(false) }

    LazyColumn(modifier.fillMaxSize()) {
        item {
            Panel("Connection") {
                Text(word, color = colour, fontWeight = FontWeight.Bold)
                Text(settings.printerName ?: "No printer chosen")
                settings.printerAddress?.let { Hint("$it  •  Bluetooth Classic, serial port (RFCOMM)") }
                if (link is Link.Failed) Text(link.message, color = Imperial.Alarm)
                if (link is Link.Disconnected && link.reason != null) Text(link.reason, color = Imperial.Alarm)
                if (!vm.hasBluetooth) Text("This device has no Bluetooth radio.", color = Imperial.Alarm)
                else if (!bluetoothOn) Text("Bluetooth is switched off.", color = Imperial.Alarm)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.hasBluetooth && !bluetoothOn) SmallButton("Turn Bluetooth on", onClick = onEnableBluetooth)
                    if (link is Link.Connected || link is Link.Connecting) {
                        SmallButton("Disconnect") { vm.disconnect() }
                    } else {
                        SmallButton("Reconnect", enabled = settings.printerAddress != null, onClick = onReconnect)
                    }
                    if (scanning) SmallButton("Stop scan") { vm.stopScan() }
                    else SmallButton("Scan for printers", onClick = onScan)
                    SmallButton("Paired devices", onClick = onShowPaired)
                }
                Toggle("Connect to the last printer on start", settings.autoConnect) { on ->
                    vm.change { it.copy(autoConnect = on) }
                }
            }
        }
        if (devices.isNotEmpty()) {
            item {
                Panel(if (scanning) "Devices (scanning...)" else "Devices") {
                    // Printers and paired devices first; the neighbours' headphones last.
                    devices.sortedWith(
                        compareByDescending<PrinterDevice> { it.looksLikePrinter }
                            .thenByDescending { it.paired }
                            .thenBy { it.name == "Unnamed device" },
                    ).forEach { device ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable(enabled = !device.lowEnergyOnly) { onConnect(device) }
                                .padding(vertical = 6.dp),
                        ) {
                            Text(
                                device.name,
                                color = if (device.address == settings.printerAddress) Imperial.Gold else Imperial.Ivory,
                                fontWeight = FontWeight.Bold,
                            )
                            Hint(
                                device.address +
                                    (if (device.paired) "  •  PAIRED" else "") +
                                    (if (device.looksLikePrinter) "  •  printer" else "") +
                                    (if (device.lowEnergyOnly) "  •  Low Energy only, not supported" else ""),
                            )
                        }
                    }
                    Hint("Tap a device to connect. An unpaired printer may ask for a PIN, usually 0000 or 1234.")
                }
            }
        }
        item {
            Panel("Printer tests") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Print test page", enabled = !print.isActive) { vm.printTest() }
                    SmallButton("Feed 10 mm", enabled = !print.isActive) { vm.feedPaper(10) }
                    SmallButton("Feed paper (100 mm)", enabled = !print.isActive) { vm.feedPaper(100) }
                    SmallButton("Stop paper feed", enabled = print.isActive) { vm.stopPrinting() }
                    SmallButton("Ask printer status", enabled = !print.isActive && !ui.asking) { vm.askPrinter() }
                }
                ui.printerReport?.let { Text(it, color = Imperial.Parchment) }
            }
        }
        item {
            Panel("Printer profile") {
                Picker(
                    "Start from preset", Presets.byId(profile.presetId), Presets.all,
                    text = { it.title }, detail = { it.note },
                ) { vm.applyPreset(it.id) }
                Hint("A preset overwrites the settings below. Profiles are remembered per printer.")
                OutlinedTextField(
                    value = settings.printerName.orEmpty(),
                    onValueChange = { name -> vm.change { it.copy(printerName = name.take(40).ifEmpty { null }) } },
                    label = { Text("Printer name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Picker("Paper width", profile.paperWidthMm, listOf(58, 80), text = { "$it mm" }) { mm ->
                    vm.changeProfile { it.copy(paperWidthMm = mm, printableDots = if (mm == 80) 576 else 384) }
                }
                NumberSlider("Printable width", profile.printableDots, 192..832, "dots, multiple of 8", 96..832) { dots ->
                    vm.changeProfile { it.copy(printableDots = dots) }
                }
                Toggle("Printer has a text font", profile.supportsText, "Turn off for graphics-only printers") { on ->
                    vm.changeProfile { it.copy(supportsText = on) }
                }
                if (profile.supportsText) {
                    Picker("Font mode", profile.outputMode, OutputMode.entries.toList(), text = { it.title }) { mode ->
                        vm.changeProfile { it.copy(outputMode = mode) }
                    }
                    Picker("Character encoding", profile.codePage, CodePage.entries.toList(), text = { it.title }) { page ->
                        vm.changeProfile { it.copy(codePage = page) }
                    }
                }
                Picker("Initialization commands", profile.initStyle, InitStyle.entries.toList(), text = { it.title }) { init ->
                    vm.changeProfile { it.copy(initStyle = init) }
                }
                NumberSlider("Extra line spacing", profile.lineSpacingDots, 0..40, "dots") { v ->
                    vm.changeProfile { it.copy(lineSpacingDots = v) }
                }
                NumberSlider("Feed after printing", profile.autoFeedMm, 0..80, "mm") { v ->
                    vm.changeProfile { it.copy(autoFeedMm = v) }
                }
                NumberSlider("Printing speed", profile.feedRateMmS, 5..120, "mm/s sent by the app", 5..200) { v ->
                    vm.changeProfile { it.copy(feedRateMmS = v) }
                }
                Hint("Lower it if long prints come out with gaps or garbage. Too low makes the printer stutter.")
                Toggle("Cutter", profile.cutterEnabled, "Only for printers that have one. Off by default.") { on ->
                    vm.changeProfile { it.copy(cutterEnabled = on) }
                }
                SmallButton(if (advanced) "Hide advanced" else "Advanced") { advanced = !advanced }
                if (advanced) {
                    Picker("Print density command", profile.densityCommand, DensityCommand.entries.toList(), text = { it.title }) { c ->
                        vm.changeProfile { it.copy(densityCommand = c) }
                    }
                    if (profile.densityCommand != DensityCommand.NONE) {
                        NumberSlider("Density", profile.density, profile.densityCommand.levels) { v ->
                            vm.changeProfile { it.copy(density = v) }
                        }
                        Hint("Lower it if the printer switches off as it starts to print.")
                    }
                    Toggle("Printer accepts GS ( K speed", profile.speedSupported) { on ->
                        vm.changeProfile { it.copy(speedSupported = on) }
                    }
                    if (profile.speedSupported) {
                        NumberSlider("Printer speed level", profile.speedLevel, 1..9) { v ->
                            vm.changeProfile { it.copy(speedLevel = v) }
                        }
                    }
                    Picker("Paper feed method", profile.feedMethod, FeedMethod.entries.toList(), text = { it.title }) { f ->
                        vm.changeProfile { it.copy(feedMethod = f) }
                    }
                    NumberSlider("RFCOMM channel (0 = automatic)", profile.rfcommChannel, 0..10, typedRange = 0..30) { v ->
                        vm.changeProfile { it.copy(rfcommChannel = v) }
                    }
                    NumberSlider("Paper sent ahead", profile.leadMm, 1..30, "mm", 1..60) { v ->
                        vm.changeProfile { it.copy(leadMm = v) }
                    }
                    Hint("This much may still print after STOP, plus whatever the printer had not finished.")
                    Toggle(
                        "One graphics command per seal", profile.bandRows == PrinterProfile.WHOLE_SEAL,
                        "What YHK mini printers expect. After a STOP the next job first finishes the cut command as blank paper.",
                    ) { on -> vm.changeProfile { it.copy(bandRows = if (on) PrinterProfile.WHOLE_SEAL else 24) } }
                    if (profile.bandRows != PrinterProfile.WHOLE_SEAL) {
                        NumberSlider("Graphics band height", profile.bandRows, 8..96, "rows", 1..128) { v ->
                            vm.changeProfile { it.copy(bandRows = v) }
                        }
                    }
                    NumberSlider("Largest single write", profile.chunkBytes, 32..1024, "bytes", 32..4096) { v ->
                        vm.changeProfile { it.copy(chunkBytes = v) }
                    }
                    Toggle(
                        "Disconnect on STOP", profile.disconnectOnStop,
                        "Also drops the link, for printers that keep printing buffered data",
                    ) { on -> vm.changeProfile { it.copy(disconnectOnStop = on) } }
                    Toggle("Print upside down", profile.rotate180, "Graphics mode only") { on ->
                        vm.changeProfile { it.copy(rotate180 = on) }
                    }
                }
            }
        }
    }
}
