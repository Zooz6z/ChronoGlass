package com.zeyad.chronoglass.ble

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.zeyad.chronoglass.ChronoGlassApp

class WatchNotificationListener : NotificationListenerService() {

    private var lastHash = 0
    private var lastTimestamp = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notif = sbn ?: return
        if (notif.isOngoing) return
        val pkg = notif.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val app = ChronoGlassApp.instance
        if (!app.database.isPackageAllowed(pkg)) return
        if (app.bleManager.state.value.status != ConnectionStatus.READY) return

        val extras = notif.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val hash = "$pkg|$title|$text".hashCode()
        val now = System.currentTimeMillis()
        if (hash == lastHash && (now - lastTimestamp) < 2500L) return
        lastHash = hash
        lastTimestamp = now

        app.bleManager.pushNotification(pkg, title, text)
    }
}
