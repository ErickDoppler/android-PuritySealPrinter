package com.example.puritysealprinter.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.puritysealprinter.print.PrinterTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID

data class PrinterDevice(
    val name: String,
    val address: String,
    val paired: Boolean,
    /** BLE-only devices cannot speak the serial protocol used here. */
    val lowEnergyOnly: Boolean,
    /** The device class says printer or imaging. A hint, not a promise. */
    val looksLikePrinter: Boolean,
)

sealed interface Link {
    data class Disconnected(val reason: String? = null) : Link
    data class Connecting(val device: PrinterDevice) : Link
    data class Connected(val device: PrinterDevice) : Link
    data class Failed(val device: PrinterDevice?, val message: String) : Link
}

/** Discovery and the one serial connection, over Bluetooth Classic RFCOMM. */
@SuppressLint("MissingPermission") // Every entry point checks through missingPermissions().
class BluetoothPrinters(private val context: Context, private val scope: CoroutineScope) {
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val _link = MutableStateFlow<Link>(Link.Disconnected())
    val link: StateFlow<Link> = _link

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val _devices = MutableStateFlow<List<PrinterDevice>>(emptyList())
    val devices: StateFlow<List<PrinterDevice>> = _devices

    private val _enabled = MutableStateFlow(isEnabled())
    val enabled: StateFlow<Boolean> = _enabled

    private var socket: BluetoothSocket? = null
    private var pendingSocket: BluetoothSocket? = null

    /** What the printer has sent since the last query. */
    private val replies = ByteArrayOutputStream()

    /** Bumped by every connect and disconnect so a slow attempt can tell it is stale. */
    private var generation = 0

    val available: Boolean get() = adapter != null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val on = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_ON
                    _enabled.value = on
                    if (!on) {
                        _scanning.value = false
                        drop("Bluetooth was switched off")
                    }
                }
                BluetoothDevice.ACTION_FOUND -> deviceFrom(intent)?.let { add(describe(it)) }
                BluetoothDevice.ACTION_NAME_CHANGED, BluetoothDevice.ACTION_BOND_STATE_CHANGED ->
                    deviceFrom(intent)?.let { device ->
                        if (_devices.value.any { it.address == device.address }) add(describe(device))
                    }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> _scanning.value = true
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> _scanning.value = false
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val gone = deviceFrom(intent)?.address
                    val connected = (_link.value as? Link.Connected)?.device?.address
                    if (gone != null && gone == connected) {
                        drop("Connection lost. Is the printer switched off or out of range?")
                    }
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        // These are system broadcasts, so the receiver has to be exported to get them.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    private fun deviceFrom(intent: Intent): BluetoothDevice? =
        @Suppress("DEPRECATION")
        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    fun isEnabled(): Boolean = try {
        adapter?.isEnabled == true
    } catch (e: SecurityException) {
        false
    }

    /** Re-reads the radio; broadcasts missed while permission was absent are covered. */
    fun refresh() {
        _enabled.value = isEnabled()
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun missingConnectPermissions(): List<String> =
        if (Build.VERSION.SDK_INT >= 31) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT).filter { !granted(it) }
        } else emptyList()

    fun missingScanPermissions(): List<String> =
        if (Build.VERSION.SDK_INT >= 31) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                .filter { !granted(it) }
        } else {
            // Before Android 12 discovery results count as location data.
            listOf(Manifest.permission.ACCESS_FINE_LOCATION).filter { !granted(it) }
        }

    /** Android 6-11 returns no discovery results while location is switched off. */
    fun locationBlocksScan(): Boolean {
        if (Build.VERSION.SDK_INT >= 31) return false
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= 28) {
            !manager.isLocationEnabled
        } else {
            !manager.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
                !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    private fun describe(device: BluetoothDevice): PrinterDevice {
        val major = device.bluetoothClass?.majorDeviceClass
        return PrinterDevice(
            name = device.name?.takeIf { it.isNotBlank() } ?: "Unnamed device",
            address = device.address,
            paired = device.bondState == BluetoothDevice.BOND_BONDED,
            lowEnergyOnly = device.type == BluetoothDevice.DEVICE_TYPE_LE,
            looksLikePrinter = major == BluetoothClass.Device.Major.IMAGING,
        )
    }

    private fun add(found: PrinterDevice) {
        _devices.update { list ->
            val index = list.indexOfFirst { it.address == found.address }
            if (index < 0) list + found else list.toMutableList().also { it[index] = found }
        }
    }

    /** Fills the list with paired devices without scanning. */
    fun loadPaired() {
        if (missingConnectPermissions().isNotEmpty()) return
        adapter?.bondedDevices?.forEach { add(describe(it)) }
    }

    /** Returns a reason when a scan cannot start. */
    fun startScan(): String? {
        val radio = adapter ?: return "This device has no Bluetooth radio."
        if (missingScanPermissions().isNotEmpty()) return "Bluetooth scanning permission has not been granted."
        if (!radio.isEnabled) return "Bluetooth is switched off."
        _devices.value = emptyList()
        loadPaired()
        radio.cancelDiscovery()
        if (!radio.startDiscovery()) return "Android refused to start a scan. Try again in a moment."
        _scanning.value = true
        return if (locationBlocksScan()) {
            "Location is switched off, so only paired devices will appear. Turn it on to find new ones."
        } else null
    }

    fun stopScan() {
        if (missingScanPermissions().isEmpty() || Build.VERSION.SDK_INT < 31) {
            runCatching { adapter?.cancelDiscovery() }
        }
        _scanning.value = false
    }

    /** Connects in the background; watch [link] for the result. */
    fun connect(address: String, channel: Int = 0) {
        val radio = adapter
        if (radio == null) {
            _link.value = Link.Failed(null, "This device has no Bluetooth radio.")
            return
        }
        if (missingConnectPermissions().isNotEmpty()) {
            _link.value = Link.Failed(null, "Bluetooth permission has not been granted.")
            return
        }
        if (!radio.isEnabled) {
            _link.value = Link.Failed(null, "Bluetooth is switched off.")
            return
        }
        val remote = try {
            radio.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            _link.value = Link.Failed(null, "Printer not found: $address is not a Bluetooth address.")
            return
        }
        val target = describe(remote)
        if (target.lowEnergyOnly) {
            _link.value = Link.Failed(
                target, "${target.name} is a Bluetooth Low Energy device. This app needs a Classic (SPP) printer.",
            )
            return
        }
        val mine = synchronized(this) {
            closeSockets()
            _link.value = Link.Connecting(target)
            ++generation
        }
        stopScan()
        scope.launch(Dispatchers.IO) { open(remote, target, channel, mine) }
    }

    private fun open(remote: BluetoothDevice, target: PrinterDevice, channel: Int, mine: Int) {
        val attempts = ArrayList<() -> BluetoothSocket>()
        if (channel > 0) attempts.add { channelSocket(remote, channel) }
        attempts.add { remote.createRfcommSocketToServiceRecord(SPP) }
        attempts.add { remote.createInsecureRfcommSocketToServiceRecord(SPP) }
        // Some cheap printers publish a wrong service record.
        if (channel <= 0) {
            attempts.add { channelSocket(remote, 1) }
            attempts.add { channelSocket(remote, 2) }
        }

        var lastError = "no response"
        val giveUpAt = System.nanoTime() + CONNECT_BUDGET_MS * 1_000_000
        for (attempt in attempts) {
            if (synchronized(this) { mine != generation }) return
            // A printer that is off fails every method; do not spend a minute proving it.
            if (System.nanoTime() > giveUpAt) break
            var candidate: BluetoothSocket? = null
            try {
                candidate = attempt()
                synchronized(this) {
                    if (mine != generation) return
                    pendingSocket = candidate
                }
                val watched = candidate
                val watchdog = scope.launch(Dispatchers.IO) {
                    delay(CONNECT_TIMEOUT_MS)
                    runCatching { watched.close() }
                }
                try {
                    candidate.connect()
                } finally {
                    watchdog.cancel()
                }
                synchronized(this) {
                    if (mine != generation) {
                        runCatching { candidate.close() }
                        return
                    }
                    pendingSocket = null
                    socket = candidate
                    onNewLink(target.address)
                    _link.value = Link.Connected(target.copy(paired = remote.bondState == BluetoothDevice.BOND_BONDED))
                }
                watchForLoss(candidate)
                return
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
                runCatching { candidate?.close() }
            }
        }
        synchronized(this) {
            if (mine != generation) return
            pendingSocket = null
            _link.value = Link.Failed(
                target,
                "Could not connect to ${target.name}. Check that it is switched on, in range and not " +
                    "connected to another app. ($lastError)",
            )
        }
    }

    private fun channelSocket(device: BluetoothDevice, channel: Int): BluetoothSocket =
        device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            .invoke(device, channel) as BluetoothSocket

    /** A blocked read is the quickest notice that the other end has gone. */
    private fun watchForLoss(open: BluetoothSocket) {
        Thread({
            val buffer = ByteArray(256)
            try {
                val input = open.inputStream
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    synchronized(replies) {
                        if (replies.size() < MAX_REPLY) replies.write(buffer, 0, count)
                    }
                }
            } catch (_: IOException) {
            }
            synchronized(this) {
                if (socket === open) drop("Connection lost. Is the printer switched off or out of range?")
            }
        }, "printer-watch").apply { isDaemon = true }.start()
    }

    /** Told the address of every new connection, before anyone can use it. */
    @Volatile
    var onNewLink: (String) -> Unit = {}

    /**
     * Sends a status request and returns whatever the printer says back within
     * [waitMillis]; empty when it says nothing. Prints no paper.
     */
    suspend fun query(command: ByteArray, waitMillis: Long = 900): ByteArray? {
        val pipe = transport() ?: return null
        synchronized(replies) { replies.reset() }
        return withContext(Dispatchers.IO) {
            try {
                pipe.write(command, 0, command.size)
            } catch (e: IOException) {
                return@withContext null
            }
            delay(waitMillis)
            synchronized(replies) { replies.toByteArray() }
        }
    }

    /** The pipe for a print job, or null when nothing is connected. */
    @Synchronized
    fun transport(): PrinterTransport? {
        val open = socket ?: return null
        return object : PrinterTransport {
            override fun write(data: ByteArray, offset: Int, length: Int) {
                if (synchronized(this@BluetoothPrinters) { socket !== open }) {
                    throw IOException("The printer disconnected.")
                }
                open.outputStream.write(data, offset, length)
                open.outputStream.flush()
            }

            override fun close() {
                runCatching { open.close() }
                synchronized(this@BluetoothPrinters) {
                    if (socket === open) drop("Connection closed to stop the print job")
                }
            }
        }
    }

    fun disconnect() = drop(null)

    @Synchronized
    private fun drop(reason: String?) {
        val busy = socket != null || pendingSocket != null
        generation++
        closeSockets()
        if (busy || reason == null) _link.value = Link.Disconnected(reason)
    }

    private fun closeSockets() {
        runCatching { pendingSocket?.close() }
        runCatching { socket?.close() }
        pendingSocket = null
        socket = null
    }

    companion object {
        private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val CONNECT_TIMEOUT_MS = 12_000L
        private const val CONNECT_BUDGET_MS = 16_000L
        private const val MAX_REPLY = 4096
    }
}
