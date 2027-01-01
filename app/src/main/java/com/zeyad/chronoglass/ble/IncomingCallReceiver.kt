package com.zeyad.chronoglass.ble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import com.zeyad.chronoglass.ChronoGlassApp

class IncomingCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return
        val app = runCatching { ChronoGlassApp.instance }.getOrNull() ?: return
        if (!app.bleManager.state.value.callerIdEnabled) return
        if (app.bleManager.state.value.status != ConnectionStatus.READY) return

        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        val resolvedName = if (number.isNotBlank()) lookupContactName(context, number) else null
        val displayTitle = resolvedName ?: number.ifBlank { "Incoming Call" }
        val displayBody = if (resolvedName != null && number.isNotBlank()) number else "مكالمة واردة"
        app.bleManager.pushIncomingCallAlert(displayTitle, displayBody)
    }

    private fun lookupContactName(context: Context, phoneNumber: String): String? = runCatching {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phoneNumber))
        context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
