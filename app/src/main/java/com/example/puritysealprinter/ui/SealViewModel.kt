package com.example.puritysealprinter.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.puritysealprinter.PurityApp
import com.example.puritysealprinter.bluetooth.Link
import com.example.puritysealprinter.bluetooth.PrinterDevice
import com.example.puritysealprinter.data.AppSettings
import com.example.puritysealprinter.data.Draft
import com.example.puritysealprinter.data.SealEntity
import com.example.puritysealprinter.escpos.InitStyle
import com.example.puritysealprinter.escpos.JobBuilder
import com.example.puritysealprinter.escpos.Presets
import com.example.puritysealprinter.escpos.PrintJob
import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.escpos.StatusQueries
import com.example.puritysealprinter.format.Composer
import com.example.puritysealprinter.format.PreparedDocument
import com.example.puritysealprinter.format.PrintStyle
import com.example.puritysealprinter.format.generateToLength
import com.example.puritysealprinter.generator.Category
import com.example.puritysealprinter.generator.GenerationRequest
import com.example.puritysealprinter.generator.LengthPreset
import com.example.puritysealprinter.generator.Markup
import com.example.puritysealprinter.generator.Role
import com.example.puritysealprinter.generator.SealDocument
import com.example.puritysealprinter.generator.TextFormat
import com.example.puritysealprinter.generator.TextGenerator
import com.example.puritysealprinter.print.PrintService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class Tab(val title: String) { SEAL("Seal"), BATCH("Batch"), LIBRARY("Library"), PRINTER("Printer") }

data class Preview(
    val document: PreparedDocument,
    /** What it was made from, so printing can reuse exactly this. */
    val markup: String,
    val style: PrintStyle,
    val profile: PrinterProfile,
)

data class BatchSeal(
    val id: Long,
    val markup: String,
    val request: GenerationRequest,
    val category: Category,
    val length: LengthPreset,
    val heightDots: Int,
)

/** Something that would overwrite hand-edited text, waiting for a yes. */
data class Confirmation(val title: String, val message: String, val action: () -> Unit)

data class UiState(
    val ready: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val tab: Tab = Tab.SEAL,
    val editing: Boolean = false,
    val preview: Preview? = null,
    val previewError: String? = null,
    val generating: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val batch: List<BatchSeal> = emptyList(),
    val message: String? = null,
    val confirmation: Confirmation? = null,
    /** PRINT was pressed without a link; the job goes once the printer answers. */
    val waitingForPrinter: Boolean = false,
    /** What the printer last said about itself. */
    val printerReport: String? = null,
    val asking: Boolean = false,
) {
    val draft: Draft get() = settings.draft
    val style: PrintStyle get() = settings.style
    val profile: PrinterProfile get() = settings.profile
}

@OptIn(FlowPreview::class)
class SealViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PurityApp
    private val generator = TextGenerator()
    private val engine = app.engine
    private val printers = app.printers
    private val dao = app.database.seals()

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    val printState = engine.state
    val link = printers.link
    val scanning = printers.scanning
    val devices = printers.devices
    val bluetoothOn = printers.enabled

    val library: StateFlow<List<SealEntity>> =
        dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val undo = ArrayDeque<String>()
    private val redo = ArrayDeque<String>()
    private var lastEditAt = 0L
    private var batchCounter = 0L
    private var autoConnectTried = false
    private var waiting: Job? = null

    private val state get() = _ui.value
    private val settings get() = state.settings

    init {
        viewModelScope.launch {
            val loaded = app.settings.load()
            _ui.update { it.copy(ready = true, settings = loaded) }
            // Measured on a YHK-CB7A: a new connection makes it drop a half-sent picture.
            printers.onNewLink = { address ->
                if (settings.profileFor(address).initStyle == InitStyle.YHK) engine.forgetOwed(address)
            }
            autoConnect()
            if (loaded.draft.markup.isBlank() && !loaded.draft.edited) compose(seed = newSeed())

            launch {
                ui.map { it.settings }.distinctUntilChanged().drop(1).debounce(300)
                    .collect { app.settings.save(it) }
            }
            launch {
                combine(
                    ui.map { it.draft.markup }.distinctUntilChanged(),
                    ui.map { it.style }.distinctUntilChanged(),
                    ui.map { it.profile }.distinctUntilChanged(),
                ) { markup, style, profile -> Triple(markup, style, profile) }
                    .debounce(120)
                    .collectLatest { (markup, style, profile) -> renderPreview(markup, style, profile) }
            }
        }
    }

    private suspend fun renderPreview(markup: String, style: PrintStyle, profile: PrinterProfile) {
        try {
            val document = withContext(Dispatchers.Default) { Composer.prepare(markup, style, profile) }
            _ui.update { it.copy(preview = Preview(document, markup, style, profile), previewError = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _ui.update { it.copy(preview = null, previewError = e.message ?: "The preview could not be drawn.") }
        } catch (e: OutOfMemoryError) {
            _ui.update { it.copy(preview = null, previewError = "The text is too large to preview.") }
        }
    }

    // ---------------------------------------------------------------- screen

    fun select(tab: Tab) = _ui.update { it.copy(tab = tab, editing = false) }

    fun openEditor() = _ui.update { it.copy(editing = true, tab = Tab.SEAL) }

    fun closeEditor() = _ui.update { it.copy(editing = false) }

    fun say(message: String) = _ui.update { it.copy(message = message) }

    fun messageShown() = _ui.update { it.copy(message = null) }

    fun dismissConfirmation() = _ui.update { it.copy(confirmation = null) }

    fun confirm() {
        val pending = state.confirmation ?: return
        _ui.update { it.copy(confirmation = null) }
        pending.action()
    }

    fun change(transform: (AppSettings) -> AppSettings) =
        _ui.update { it.copy(settings = transform(it.settings)) }

    fun changeStyle(transform: (PrintStyle) -> PrintStyle) = change { it.copy(style = transform(it.style)) }

    private fun changeDraft(transform: (Draft) -> Draft) = change { it.copy(draft = transform(it.draft)) }

    fun toggleFavouriteCategory(category: Category) = change {
        val set = it.favouriteCategories
        it.copy(favouriteCategories = if (category in set) set - category else set + category)
    }

    // ------------------------------------------------------------ generation

    private fun newSeed(): Long = Random.nextLong(1, 1_000_000_000L)

    /** Runs [action] now, or asks first if it would throw away hand-written words. */
    private fun replacingText(action: () -> Unit) {
        val draft = state.draft
        when {
            draft.locked -> say("This text is locked. Unlock it to replace it.")
            draft.edited && draft.markup.isNotBlank() -> _ui.update {
                it.copy(
                    confirmation = Confirmation(
                        "Replace your edited text?",
                        "Your changes will be replaced. Save the seal to the library first to keep them.",
                        action,
                    ),
                )
            }
            else -> action()
        }
    }

    fun generate() = replacingText { compose(seed = newSeed()) }

    /** The same kind of seal as the one shown, worded differently. */
    fun anotherVersion() = replacingText {
        val request = state.draft.request
        if (request == null) compose(seed = newSeed())
        else compose(request.category, request.format, newSeed(), fixedChars = request.targetChars)
    }

    fun generateFromSeed(seed: Long) = replacingText { compose(seed = seed) }

    fun randomSeal() = replacingText {
        val category = randomCategory()
        compose(category, TextFormat.RANDOM, newSeed())
    }

    fun randomCategoryAndGenerate() = replacingText {
        val category = randomCategory()
        change { it.copy(category = category) }
        compose(category, settings.format, newSeed())
    }

    fun randomizeEverything() = replacingText {
        val category = randomCategory()
        val format = TextFormat.entries.random()
        val length = LengthPreset.entries.filter { it != LengthPreset.CUSTOM }.random()
        change { it.copy(category = category, format = format, length = length) }
        compose(category, format, newSeed())
    }

    private fun randomCategory(): Category {
        val favourites = settings.favouriteCategories.filter { it != Category.RANDOM }
        return if (settings.randomFromFavourites && favourites.isNotEmpty()) favourites.random()
        else Category.concrete.random()
    }

    private fun targetChars(length: LengthPreset) =
        if (length == LengthPreset.CUSTOM) settings.customChars else length.chars

    private fun buildDocument(
        category: Category,
        format: TextFormat,
        seed: Long,
        length: LengthPreset,
        fixedChars: Int?,
        snapshot: AppSettings,
    ): SealDocument {
        val request = GenerationRequest(
            category = category,
            format = format,
            targetChars = fixedChars ?: targetChars(length),
            seed = seed,
            sealNumber = snapshot.sealNumbers,
            language = snapshot.language,
            emblem = snapshot.emblem,
        )
        return if (fixedChars == null && length == LengthPreset.CUSTOM && snapshot.customByLength) {
            generator.generateToLength(request, snapshot.customMillimetres * snapshot.profile.dotsPerMm) {
                Composer.heightDots(it, snapshot.style, snapshot.profile)
            }
        } else generator.generate(request)
    }

    private fun compose(
        category: Category = settings.category,
        format: TextFormat = settings.format,
        seed: Long,
        fixedChars: Int? = null,
    ) {
        val snapshot = settings
        // The last result belongs to the text being replaced.
        engine.dismissResult()
        _ui.update { it.copy(generating = true) }
        viewModelScope.launch {
            val document = withContext(Dispatchers.Default) {
                buildDocument(category, format, seed, snapshot.length, fixedChars, snapshot)
            }
            val markup = document.toMarkup()
            remember(state.draft.markup)
            val id = addToHistory(markup, document.category, seed)
            changeDraft { Draft(markup, document.request, markup, edited = false, locked = false, libraryId = id) }
            _ui.update { it.copy(generating = false) }
            val wanted = document.request.targetChars
            if (snapshot.length == LengthPreset.CUSTOM && !snapshot.customByLength && fixedChars == null &&
                document.characterCount() < wanted * 3 / 4
            ) {
                say("This category has no more distinct lines: ${document.characterCount()} characters.")
            }
        }
    }

    fun regenerateSection(role: Role) = replacingText {
        val request = state.draft.request ?: return@replacingText
        viewModelScope.launch {
            val document = withContext(Dispatchers.Default) {
                generator.regenerate(generator.generate(request), role)
            }
            val markup = document.toMarkup()
            remember(state.draft.markup)
            changeDraft { it.copy(markup = markup, generated = markup, request = document.request, edited = false) }
        }
    }

    /** The sections of the generated document, for the regenerate menu. */
    fun sections(): List<Role> {
        val request = state.draft.request ?: return emptyList()
        return generator.generate(request).sections.map { it.role }
    }

    fun toggleLock() = changeDraft { it.copy(locked = !it.locked) }

    // ---------------------------------------------------------------- editor

    private fun remember(text: String) {
        if (text.isEmpty() || undo.lastOrNull() == text) return
        undo.addLast(text)
        while (undo.size > 100) undo.removeFirst()
        redo.clear()
        publishHistory()
    }

    private fun publishHistory() = _ui.update { it.copy(canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }

    private fun setText(text: String) = changeDraft {
        it.copy(markup = text, edited = text != it.generated)
    }

    /** Typing within a second of the last key press is one undo step. */
    fun edit(text: String) {
        if (text == state.draft.markup) return
        val now = System.currentTimeMillis()
        if (now - lastEditAt > 1_000 || undo.isEmpty()) remember(state.draft.markup)
        lastEditAt = now
        redo.clear()
        setText(text)
        publishHistory()
    }

    fun undoEdit() {
        val previous = undo.removeLastOrNull() ?: return
        redo.addLast(state.draft.markup)
        lastEditAt = 0
        setText(previous)
        publishHistory()
    }

    fun redoEdit() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(state.draft.markup)
        lastEditAt = 0
        setText(next)
        publishHistory()
    }

    fun clearText() {
        remember(state.draft.markup)
        setText("")
    }

    fun restoreGenerated() {
        val generated = state.draft.generated
        if (generated.isEmpty()) return say("There is no generated version to restore.")
        remember(state.draft.markup)
        setText(generated)
    }

    // --------------------------------------------------------------- library

    private suspend fun addToHistory(markup: String, category: Category, seed: Long): Long {
        val id = dao.insert(
            SealEntity(
                title = Markup.title(markup), text = markup, category = category.name, seed = seed,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        dao.trimHistory(HISTORY_KEPT)
        return id
    }

    private fun currentCategory(): Category {
        val request = state.draft.request ?: return settings.category
        return request.category
    }

    /** Saves the current text, returning its library id. */
    private suspend fun store(): Long {
        val draft = state.draft
        val now = System.currentTimeMillis()
        val existing = draft.libraryId
        if (existing != null && dao.overwrite(existing, Markup.title(draft.markup), draft.markup, draft.edited, now) > 0) {
            return existing
        }
        val id = dao.insert(
            SealEntity(
                title = Markup.title(draft.markup), text = draft.markup, category = currentCategory().name,
                seed = draft.request?.seed, saved = true, edited = draft.edited, updatedAt = now,
            ),
        )
        changeDraft { it.copy(libraryId = id) }
        return id
    }

    fun save() {
        if (Markup.isEmpty(state.draft.markup)) return say("There is nothing to save.")
        viewModelScope.launch {
            store()
            say("Seal saved to the library.")
        }
    }

    fun favouriteCurrent() {
        if (Markup.isEmpty(state.draft.markup)) return say("There is nothing to mark.")
        viewModelScope.launch {
            val id = store()
            dao.setFavourite(id, true)
            say("Added to favourites.")
        }
    }

    fun load(seal: SealEntity) = replacingText {
        remember(state.draft.markup)
        changeDraft {
            Draft(markup = seal.text, request = null, generated = seal.text, libraryId = seal.id)
        }
        select(Tab.SEAL)
    }

    fun setFavourite(seal: SealEntity, favourite: Boolean) {
        viewModelScope.launch { dao.setFavourite(seal.id, favourite) }
    }

    fun delete(seal: SealEntity) = _ui.update {
        it.copy(
            confirmation = Confirmation("Delete this seal?", "\"${seal.title}\" will be removed for good.") {
                viewModelScope.launch {
                    dao.delete(seal.id)
                    if (state.draft.libraryId == seal.id) changeDraft { d -> d.copy(libraryId = null) }
                }
            },
        )
    }

    // ----------------------------------------------------------------- batch

    fun addToBatch(count: Int, category: Category, length: LengthPreset) {
        val snapshot = settings
        _ui.update { it.copy(generating = true) }
        viewModelScope.launch {
            val made = withContext(Dispatchers.Default) {
                List(count.coerceIn(1, MAX_BATCH - state.batch.size)) {
                    makeBatchSeal(if (category == Category.RANDOM) randomCategory() else category, length, snapshot)
                }
            }
            _ui.update { it.copy(batch = (it.batch + made).take(MAX_BATCH), generating = false) }
        }
    }

    private fun makeBatchSeal(category: Category, length: LengthPreset, snapshot: AppSettings): BatchSeal {
        val document = buildDocument(category, snapshot.format, newSeed(), length, null, snapshot)
        val markup = document.toMarkup()
        return BatchSeal(
            ++batchCounter, markup, document.request, document.category, length,
            Composer.heightDots(markup, snapshot.style, snapshot.profile),
        )
    }

    fun addCurrentToBatch() {
        val draft = state.draft
        if (Markup.isEmpty(draft.markup)) return say("There is nothing to add.")
        if (state.batch.size >= MAX_BATCH) return say("The queue is full.")
        val request = draft.request ?: GenerationRequest(settings.category, settings.format, draft.markup.length, 0)
        val seal = BatchSeal(
            ++batchCounter, draft.markup, request, currentCategory(), settings.length,
            Composer.heightDots(draft.markup, settings.style, settings.profile),
        )
        _ui.update { it.copy(batch = it.batch + seal) }
        say("Added to the print queue.")
    }

    fun rerollBatch(seal: BatchSeal) {
        val snapshot = settings
        viewModelScope.launch {
            val fresh = withContext(Dispatchers.Default) { makeBatchSeal(seal.category, seal.length, snapshot) }
            _ui.update { s -> s.copy(batch = s.batch.map { if (it.id == seal.id) fresh else it }) }
        }
    }

    fun removeFromBatch(seal: BatchSeal) = _ui.update { s -> s.copy(batch = s.batch.filter { it.id != seal.id }) }

    fun clearBatch() = _ui.update { it.copy(batch = emptyList()) }

    // -------------------------------------------------------------- printing

    private fun startJob(
        title: String,
        feedOnly: Boolean = false,
        build: (checkCancelled: () -> Unit) -> PrintJob,
    ): Boolean {
        if (engine.state.value.isActive || state.waitingForPrinter) {
            say("A print job is already running.")
            return false
        }
        if (link.value is Link.Connected) return send(title, feedOnly, build)

        val address = settings.printerAddress
        val problem = when {
            !printers.isEnabled() -> "Bluetooth is switched off."
            address == null -> "No printer is chosen. Pick one on the Printer tab."
            printers.missingConnectPermissions().isNotEmpty() -> "Press Reconnect to allow Bluetooth first."
            else -> null
        }
        if (problem != null || address == null) {
            problem?.let { say(it) }
            return false
        }
        // Small printers drop the link when idle. Connect once for this press, never again by itself.
        _ui.update { it.copy(waitingForPrinter = true) }
        if (link.value !is Link.Connecting) printers.connect(address, settings.profile.rfcommChannel)
        waiting = viewModelScope.launch {
            val result = link.first { it !is Link.Connecting }
            _ui.update { it.copy(waitingForPrinter = false) }
            if (result is Link.Connected) send(title, feedOnly, build)
            else say("Nothing was printed: the printer did not answer.")
        }
        return true
    }

    private fun send(title: String, feedOnly: Boolean, build: (checkCancelled: () -> Unit) -> PrintJob): Boolean {
        val connected = link.value as? Link.Connected
        val transport = printers.transport()
        if (connected == null || transport == null) {
            say("No printer is connected.")
            return false
        }
        val profile = settings.profileFor(connected.device.address)
        val started = engine.start(
            title, connected.device.address, transport, profile.disconnectOnStop, feedOnly, build,
        )
        if (started) PrintService.start(app)
        return started
    }

    fun print() {
        val markup = state.draft.markup
        if (Markup.isEmpty(markup)) return say("The document is empty. Generate or write some text first.")
        val style = settings.style
        val profile = settings.profile
        // The very object on screen, when it still matches what is being printed.
        val shown = state.preview?.takeIf { it.markup == markup && it.style == style && it.profile == profile }
        val title = Markup.title(markup)
        startJob(title) { check ->
            val document = shown?.document ?: Composer.prepare(markup, style, profile, check)
            JobBuilder.print(title, listOf(document), profile, check)
        }
    }

    fun printBatch() {
        val batch = state.batch
        if (batch.isEmpty()) return say("The print queue is empty.")
        val style = settings.style
        val profile = settings.profile
        startJob("${batch.size} seals") { check ->
            val documents = batch.map {
                check()
                Composer.prepare(it.markup, style, profile, check)
            }
            JobBuilder.print("${batch.size} seals", documents, profile, check)
        }
    }

    fun printTest() {
        val profile = settings.profile
        // The test page always uses plain settings, whatever the seal looks like.
        val style = PrintStyle(allCaps = true)
        startJob("Printer test") { check ->
            val document = Composer.prepare(TEST_PAGE, style, profile, check)
            JobBuilder.print("Printer test", listOf(document), profile.copy(autoFeedMm = 16), check)
        }
    }

    fun feedPaper(millimetres: Int) {
        val profile = settings.profile
        startJob("Feeding ${millimetres} mm", feedOnly = true) { JobBuilder.feedOnly(profile, millimetres) }
    }

    fun stopPrinting() {
        if (state.waitingForPrinter) {
            waiting?.cancel()
            printers.disconnect()
            _ui.update { it.copy(waitingForPrinter = false) }
            say("Cancelled before anything was sent.")
            return
        }
        engine.stop()
    }

    fun dismissPrintResult() = engine.dismissResult()

    /** Reads the printer's own status, connecting first if the link has dropped. */
    fun askPrinter() {
        if (engine.state.value.isActive || state.asking || state.waitingForPrinter) {
            return say("Wait for the current job to finish.")
        }
        val address = settings.printerAddress ?: return say("Choose a printer first.")
        _ui.update { it.copy(asking = true, printerReport = "Asking...") }
        viewModelScope.launch {
            if (link.value !is Link.Connected) {
                if (link.value !is Link.Connecting) printers.connect(address, settings.profile.rfcommChannel)
                link.first { it !is Link.Connecting }
            }
            if (engine.owedBytes(address) > 0) {
                // It would take the question for part of the picture.
                _ui.update {
                    it.copy(
                        asking = false,
                        printerReport = "The printer is still waiting for the rest of a stopped seal and cannot answer. " +
                            "Print again, feed paper, or switch it off and on.",
                    )
                }
                return@launch
            }
            val lines = ArrayList<String>()
            if (link.value is Link.Connected) {
                for (query in StatusQueries.forProfile(settings.profile)) {
                    val reply = printers.query(query.command) ?: break
                    val text = StatusQueries.describe(reply)
                    lines += "${query.label}: $text"
                    Log.i("PrinterReply", "${query.label}: $text")
                    StatusQueries.millivolts(text)?.let {
                        val cells = if (it > TWO_CELLS_MV) 2 else 1
                        lines += if (it < LOW_BATTERY_MV * cells) {
                            "Battery ${it / 1000f} V: low. Charge the printer before printing."
                        } else "Battery ${it / 1000f} V"
                    }
                }
            }
            val report = if (lines.isEmpty()) "The printer did not answer." else lines.joinToString("\n")
            _ui.update { it.copy(asking = false, printerReport = report) }
        }
    }

    // --------------------------------------------------------------- printer

    fun bluetoothPermissionsForScan() = printers.missingScanPermissions()

    fun bluetoothPermissionsForConnect() = printers.missingConnectPermissions()

    val hasBluetooth: Boolean get() = printers.available

    fun refreshBluetooth() {
        printers.refresh()
        printers.loadPaired()
        autoConnect()
    }

    private fun autoConnect() {
        val current = settings
        val address = current.printerAddress ?: return
        if (autoConnectTried || !state.ready || !current.autoConnect) return
        if (!printers.isEnabled() || printers.missingConnectPermissions().isNotEmpty()) return
        autoConnectTried = true
        if (link.value is Link.Disconnected) printers.connect(address, current.profile.rfcommChannel)
    }

    fun scan() {
        printers.startScan()?.let { say(it) }
    }

    fun stopScan() = printers.stopScan()

    fun connect(device: PrinterDevice) {
        if (engine.state.value.isActive) return say("Stop the print job before changing printers.")
        change {
            val profiles = if (device.address in it.profiles) it.profiles
            else it.profiles + (device.address to Presets.suggestFor(device.name).profile)
            it.copy(printerAddress = device.address, printerName = device.name, profiles = profiles)
        }
        printers.connect(device.address, settings.profile.rfcommChannel)
    }

    fun reconnect() {
        val address = settings.printerAddress ?: return say("Choose a printer first.")
        printers.connect(address, settings.profile.rfcommChannel)
    }

    fun disconnect() {
        if (engine.state.value.isActive) return say("Stop the print job before disconnecting.")
        printers.disconnect()
    }

    fun changeProfile(transform: (PrinterProfile) -> PrinterProfile) = change {
        val key = it.printerAddress ?: AppSettings.DEFAULT_PROFILE
        it.copy(profiles = it.profiles + (key to transform(it.profile).sanitised()))
    }

    fun applyPreset(id: String) = changeProfile { Presets.byId(id).profile }

    /** Leaving the screen must not lose the last few keystrokes. */
    fun flush() {
        if (state.ready) app.scope.launch { app.settings.save(settings) }
    }

    companion object {
        const val MAX_BATCH = 20
        /** A single lithium cell under this sags badly when the print head heats. */
        /** Per lithium cell; a pack above [TWO_CELLS_MV] has two of them. */
        private const val LOW_BATTERY_MV = 3500
        private const val TWO_CELLS_MV = 5000
        private const val HISTORY_KEPT = 100
        val TEST_PAGE = listOf(
            "# IMPERIAL PRINT SYSTEM", "",
            "= PRINTER CONNECTION VERIFIED", "",
            "= TEST DOCUMENT COMPLETE", "",
            "---",
        ).joinToString("\n")
    }
}
