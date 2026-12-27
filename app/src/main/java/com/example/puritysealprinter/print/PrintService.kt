package com.example.puritysealprinter.print

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.puritysealprinter.MainActivity
import com.example.puritysealprinter.PurityApp
import com.example.puritysealprinter.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while a job runs with the app in the background, and
 * puts STOP PRINTING in the notification. The job itself belongs to the
 * [PrintEngine]; this service only mirrors it.
 */
class PrintService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = (application as PurityApp).engine
        if (intent?.action == ACTION_STOP) engine.stop()

        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Printing", NotificationManager.IMPORTANCE_LOW),
            )
        }
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION, notification(engine.state.value),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Foreground service refused; printing continues while the app is open", e)
            stopSelf()
            return START_NOT_STICKY
        }

        if (watcher == null) {
            watcher = scope.launch {
                engine.state.collect { state ->
                    if (state.isActive) {
                        manager.notify(NOTIFICATION, notification(state))
                        // Android drops notification updates that come faster than a few a second.
                        delay(400)
                    } else {
                        ServiceCompat.stopForeground(this@PrintService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
        // Never restarted: a job that died with the process must not print again.
        return START_NOT_STICKY
    }

    private fun notification(state: PrintState): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, PrintService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val progress = (state as? PrintState.Printing)?.progress
        val text = when {
            state is PrintState.Cancelling -> "Cancelling..."
            progress == null || progress.preparing -> "Preparing the document"
            else -> "${(progress.fraction * 100).toInt()}% sent, about ${progress.secondsLeft} s left"
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle("Printing purity seal")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setColor(0xFF9B1C1C.toInt())
            .setProgress(100, ((progress?.fraction ?: 0f) * 100).toInt(), progress?.preparing != false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "STOP PRINTING", stop)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PrintService"
        private const val CHANNEL = "printing"
        private const val NOTIFICATION = 1
        private const val ACTION_STOP = "com.example.puritysealprinter.STOP"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, PrintService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Could not start the print service", e)
            }
        }
    }
}
