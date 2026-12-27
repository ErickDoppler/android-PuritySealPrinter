package com.example.puritysealprinter.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab as MaterialTab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.puritysealprinter.MainActivity
import com.example.puritysealprinter.print.PrintProgress
import com.example.puritysealprinter.print.PrintState

@Composable
fun SealRoot(vm: SealViewModel) {
    val activity = LocalContext.current as MainActivity
    val ui by vm.ui.collectAsStateWithLifecycle()
    val print by vm.printState.collectAsStateWithLifecycle()
    val link by vm.link.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val devices by vm.devices.collectAsStateWithLifecycle()
    val bluetoothOn by vm.bluetoothOn.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var permissionRefused by remember { mutableStateOf(false) }

    // What to do once the permission dialog is answered.
    var afterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val next = afterPermission
        afterPermission = null
        if (result.values.all { it }) {
            permissionRefused = false
            vm.refreshBluetooth()
            next?.invoke()
        } else {
            permissionRefused = true
        }
    }

    fun withPermissions(missing: List<String>, then: () -> Unit) {
        if (missing.isEmpty()) then()
        else {
            afterPermission = then
            permissions.launch(missing.toTypedArray())
        }
    }

    val enableBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.refreshBluetooth()
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Ask for the notification with its STOP action when the first job starts, without delaying it.
    LaunchedEffect(print.isActive) {
        if (print.isActive && Build.VERSION.SDK_INT >= 33 && !activity.hasNotificationPermission()) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val view = LocalView.current
    DisposableEffect(print.isActive) {
        view.keepScreenOn = print.isActive
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            vm.messageShown()
            snackbar.showSnackbar(it)
        }
    }

    BackHandler(enabled = ui.editing || ui.tab != Tab.SEAL) {
        if (ui.editing) vm.closeEditor() else vm.select(Tab.SEAL)
    }

    val reconnect = { withPermissions(vm.bluetoothPermissionsForConnect()) { vm.reconnect() } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
                Text(
                    "PURITY SEAL PRINTER",
                    style = MaterialTheme.typography.titleLarge,
                    color = Imperial.Gold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                TabRow(selectedTabIndex = ui.tab.ordinal) {
                    Tab.entries.forEach { tab ->
                        MaterialTab(
                            selected = ui.tab == tab,
                            onClick = { vm.select(tab) },
                            text = {
                                Text(
                                    if (tab == Tab.BATCH && ui.batch.isNotEmpty()) "${tab.title} (${ui.batch.size})"
                                    else tab.title,
                                )
                            },
                        )
                    }
                }
            }
        },
        bottomBar = { ActionBar(vm, ui, print, reconnect) },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            if (permissionRefused) {
                Panel("Bluetooth permission refused") {
                    Text("The app cannot find or reach a printer without it. Everything else still works.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton("Open app settings") { activity.openAppSettings() }
                        SmallButton("Dismiss") { permissionRefused = false }
                    }
                }
            }
            // A panel and not a dialog, so that it can never cover the STOP button.
            ui.confirmation?.let { question ->
                Panel(question.title) {
                    Text(question.message)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton("Yes, go on") { vm.confirm() }
                        SmallButton("Keep my text") { vm.dismissConfirmation() }
                    }
                }
            }
            when {
                !ui.ready -> Text("Awakening the machine spirit...", Modifier.padding(16.dp))
                ui.editing -> EditorScreen(vm, ui)
                ui.tab == Tab.SEAL -> SealScreen(vm, ui, link, scanning, print, reconnect)
                ui.tab == Tab.BATCH -> BatchScreen(vm, ui, print)
                ui.tab == Tab.LIBRARY -> LibraryScreen(vm, library)
                else -> PrinterScreen(
                    vm, ui, link, scanning, devices, bluetoothOn, print,
                    onScan = { withPermissions(vm.bluetoothPermissionsForScan()) { vm.scan() } },
                    onConnect = { device ->
                        withPermissions(vm.bluetoothPermissionsForConnect()) { vm.connect(device) }
                    },
                    onReconnect = reconnect,
                    onEnableBluetooth = {
                        withPermissions(vm.bluetoothPermissionsForConnect()) {
                            enableBluetooth.launch(activity.enableBluetoothIntent())
                        }
                    },
                    onShowPaired = {
                        withPermissions(vm.bluetoothPermissionsForConnect()) { vm.refreshBluetooth() }
                    },
                )
            }
        }
    }
}

/** Generate, print and STOP, on every screen. */
@Composable
private fun ActionBar(vm: SealViewModel, ui: UiState, print: PrintState, reconnect: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val busy = print.isActive || ui.waitingForPrinter
        if (ui.waitingForPrinter) {
            Text("CONNECTING TO THE PRINTER, then printing", color = Imperial.Gold)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else PrintStatus(vm, print)
        if (ui.tab == Tab.SEAL && !ui.editing && !busy) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.generate() },
                    enabled = !ui.generating && !ui.draft.locked,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(4.dp),
                ) { Text(if (ui.draft.locked) "LOCKED" else "GENERATE", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { vm.print() },
                    enabled = !ui.generating,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Imperial.Parchment, contentColor = Imperial.Ink,
                    ),
                ) {
                    val again = print is PrintState.Completed
                    Text(if (again) "PRINT AGAIN" else "PRINT", fontWeight = FontWeight.Bold)
                }
            }
        }
        Button(
            onClick = { vm.stopPrinting() },
            enabled = print is PrintState.Printing || ui.waitingForPrinter,
            modifier = Modifier.fillMaxWidth().height(if (busy) 76.dp else 40.dp),
            shape = RoundedCornerShape(4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Imperial.Alarm,
                contentColor = Color.White,
                disabledContainerColor = Color(0xFF3A1815),
                disabledContentColor = Color(0xFF8A6A66),
            ),
        ) {
            Text(
                "STOP PRINTING",
                fontWeight = FontWeight.Black,
                fontSize = if (busy) 24.sp else 14.sp,
                letterSpacing = 2.sp,
            )
        }
    }
}

private fun describe(progress: PrintProgress): String {
    val seal = if (progress.documents > 1) "Seal ${progress.document + 1} of ${progress.documents}  •  " else ""
    val lines = if (progress.totalLines > 0) "${progress.linesSent} of ${progress.totalLines} lines sent" else
        "${(progress.fraction * 100).toInt()}% sent"
    return seal + lines
}

@Composable
private fun PrintStatus(vm: SealViewModel, print: PrintState) {
    when (print) {
        PrintState.Idle -> Unit
        is PrintState.Printing -> {
            val p = print.progress
            Text(
                if (p.preparing) "PREPARING: ${p.title}" else
                    (if (p.feedOnly) "FEEDING PAPER" else "PRINTING") + "  •  " + describe(p) +
                        "  •  ≈ ${p.secondsLeft} s left",
                color = Imperial.Gold,
            )
            if (p.preparing) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator(progress = { p.fraction }, modifier = Modifier.fillMaxWidth())
        }
        is PrintState.Cancelling -> {
            Text("CANCELLING...", color = Imperial.Alarm, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = Imperial.Alarm)
        }
        is PrintState.Cancelled -> Result(
            vm, "✖ PRINT CANCELLED", Imperial.Alarm,
            (if (print.progress.feedOnly) "Feed stopped. " else "${describe(print.progress)}. The seal is incomplete. ") +
                "Nothing more was sent; paper already in the printer may still come out." +
                (if (print.connectionClosed) " The connection was closed." else ""),
        )
        is PrintState.Completed -> Result(
            vm, "✔ PRINT COMPLETE", Imperial.Verdant,
            if (print.progress.feedOnly) "Paper fed." else "${print.progress.totalLines} lines sent to the printer.",
        )
        is PrintState.Failed -> Result(
            vm, "⚠ PRINT FAILED", Imperial.Alarm,
            "${print.message} ${describe(print.progress)}. Nothing will be resent on its own.",
        )
    }
}

@Composable
private fun Result(vm: SealViewModel, title: String, colour: Color, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colour, fontWeight = FontWeight.Bold)
            Hint(detail)
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { vm.dismissPrintResult() }) { Text("Dismiss") }
    }
}
