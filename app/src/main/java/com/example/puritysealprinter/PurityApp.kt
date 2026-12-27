package com.example.puritysealprinter

import android.app.Application
import android.content.Context
import android.graphics.Typeface
import com.example.puritysealprinter.bluetooth.BluetoothPrinters
import com.example.puritysealprinter.data.SealDatabase
import com.example.puritysealprinter.data.SettingsStore
import com.example.puritysealprinter.format.Renderer
import com.example.puritysealprinter.print.OwedBytes
import com.example.puritysealprinter.print.PrintEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private class StoredOwedBytes(context: Context) : OwedBytes {
    private val prefs = context.getSharedPreferences("owed_bytes", Context.MODE_PRIVATE)
    override fun get(printerKey: String) = prefs.getInt(printerKey, 0)
    override fun set(printerKey: String, bytes: Int) {
        prefs.edit().putInt(printerKey, bytes).apply()
    }
}

/** The things that must outlive the screen: the connection and any print job. */
class PurityApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val engine by lazy { PrintEngine(scope, owed = StoredOwedBytes(this)) }
    val printers by lazy { BluetoothPrinters(this, scope) }
    val settings by lazy { SettingsStore(this) }
    val database by lazy { SealDatabase.open(this) }

    override fun onCreate() {
        super.onCreate()
        Renderer.calibanFace = Typeface.createFromAsset(assets, "fonts/caliban_angelus.ttf")
    }
}
