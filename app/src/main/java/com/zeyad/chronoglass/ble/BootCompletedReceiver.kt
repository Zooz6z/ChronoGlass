package com.zeyad.chronoglass.ble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zeyad.chronoglass.ChronoGlassApp

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val saved = ChronoGlassApp.instance.database.getSavedWatches().firstOrNull() ?: return
            ChronoGlassApp.instance.bleManager.connect(saved.address, saved.name)
        }
    }
}
