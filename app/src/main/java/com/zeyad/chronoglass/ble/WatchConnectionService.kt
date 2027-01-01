package com.zeyad.chronoglass.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zeyad.chronoglass.ChronoGlassApp
import com.zeyad.chronoglass.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class WatchConnectionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val watchName = intent?.getStringExtra(EXTRA_WATCH_NAME) ?: "HK Pro Max"
        startForeground(NOTIFICATION_ID, buildNotification(watchName, "Maintaining BLE link..."))

        scope.launch {
            ChronoGlassApp.instance.bleManager.state.collectLatest { st ->
                val subtitle = when (st.status) {
                    ConnectionStatus.READY -> "Connected • Battery ${st.batteryPercent}% • ${st.steps} steps"
                    ConnectionStatus.RECONNECTING -> st.statusMessage
                    else -> st.statusMessage
                }
                val nm = getSystemService(NotificationManager::class.java)
                nm.notify(NOTIFICATION_ID, buildNotification(st.connectedName ?: watchName, subtitle))
            }
        }
        return START_STICKY
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("ChronoGlass • $title")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Watch Connection",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps HK11 / HK12 Pro Max connected reliably in background"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "chronoglass_ble_channel"
        private const val NOTIFICATION_ID = 1112
        private const val EXTRA_WATCH_NAME = "watch_name"
        private const val EXTRA_WATCH_ADDR = "watch_addr"

        fun start(context: Context, watchName: String, address: String) {
            val intent = Intent(context, WatchConnectionService::class.java).apply {
                putExtra(EXTRA_WATCH_NAME, watchName)
                putExtra(EXTRA_WATCH_ADDR, address)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WatchConnectionService::class.java))
        }
    }
}
