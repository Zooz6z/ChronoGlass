package com.zeyad.chronoglass.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.ContactsContract
import android.provider.MediaStore
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.ConnectionStatus
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.ui.components.ClockPosition
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import com.zeyad.chronoglass.ui.components.WatchBezelPreview
import com.zeyad.chronoglass.ui.i18n.AppStrings
import dev.chrisbanes.haze.HazeState
import java.util.Locale

@Composable
fun WatchCenterScreen(
    state: WatchUiState, strings: AppStrings, bleManager: BleWatchManager, hazeState: HazeState,
    darkTheme: Boolean, onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    var selectedPreset by remember { mutableIntStateOf(0) }
    var customBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var clockPosition by remember { mutableStateOf(ClockPosition.CENTER) }
    var clockColorIndex by remember { mutableIntStateOf(0) }
    var showWidgets by remember { mutableStateOf(true) }
    var showAllBleDevices by remember { mutableStateOf(false) }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var qrTitle by remember { mutableStateOf("") }
    var qrContent by remember { mutableStateOf("") }

    val colorChoices = listOf(Color.White, Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFFF472B6), Color(0xFF0F172A))
    val dialPresets = listOf("Light Pink", "Titanium", "Modular", "Solar", "Vintage LCD")

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                customBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ -> d.isMutableRequired = true }
                } else { @Suppress("DEPRECATION") MediaStore.Images.Media.getBitmap(context.contentResolver, uri) }
            }
        }
    }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getString(0)
                        val name = c.getString(1).orEmpty()
                        contactName = name
                        context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                            arrayOf(id), null
                        )?.use { pc -> if (pc.moveToFirst()) contactPhone = pc.getString(0).orEmpty() }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.myWatch, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(strings.watchSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    WatchBezelPreview(selectedPreset, customBitmap, clockPosition, colorChoices[clockColorIndex], showWidgets, state.batteryPercent, state.steps)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.connectedName ?: strings.notConnected, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${state.connectedModel.chipset}\n${state.firmwareVersion} • MTU ${state.negotiatedMtu}B", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(state.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        if (state.status == ConnectionStatus.READY) {
                            OutlinedButton(onClick = { bleManager.disconnect() }, modifier = Modifier.fillMaxWidth()) { Text(strings.disconnect) }
                        } else {
                            Button(onClick = { onRequestPermissions(); if (state.status == ConnectionStatus.SCANNING) bleManager.stopScan() else bleManager.startScan() }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.BluetoothSearching, null); Spacer(Modifier.padding(3.dp))
                                Text(if (state.status == ConnectionStatus.SCANNING) strings.stopScan else strings.scanHk)
                            }
                        }
                    }
                }
            }
        }
        if (state.scannedDevices.isNotEmpty()) {
            val filtered = if (showAllBleDevices) state.scannedDevices else state.scannedDevices.filter { it.isHkWearFit }
            item {
                LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${strings.nearbyWatches} (${filtered.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            OutlinedButton(onClick = { showAllBleDevices = !showAllBleDevices }) { Text(if (showAllBleDevices) strings.hkOnly else strings.showAll) }
                        }
                        filtered.forEach { dev ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (dev.isHkWearFit) "${dev.name} ★" else dev.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${dev.address} • ${dev.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(onClick = { bleManager.connect(dev.address, dev.name) }) { Text(strings.pair) }
                            }
                        }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.faceStudio, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(state.watchfaceStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(dialPresets) { idx, label ->
                            FilledTonalButton(onClick = { selectedPreset = idx; customBitmap = null }) {
                                Text(if (selectedPreset == idx && customBitmap == null) "✓ $label" else label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(strings.timePosition, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(ClockPosition.entries) { _, pos ->
                            OutlinedButton(onClick = { clockPosition = pos }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                val lbl = if (strings.isArabic) pos.labelAr else pos.labelEn
                                Text(if (clockPosition == pos) "✓ $lbl" else lbl, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.clockColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        colorChoices.forEachIndexed { i, col ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp).clip(CircleShape).background(col)
                                    .border(if (clockColorIndex == i) 2.5.dp else 1.dp, if (clockColorIndex == i) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                    .clickable { clockColorIndex = i }
                            )
                        }
                    }
                    WatchSwitchRow(strings.showWidgets, "", showWidgets) { showWidgets = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Image, null); Spacer(Modifier.padding(3.dp)); Text(strings.pickPhoto)
                        }
                        Button(onClick = {
                            val bmp = customBitmap
                            if (bmp != null) bleManager.uploadCustomWatchface(bmp) else Toast.makeText(context, strings.pickPhoto, Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.weight(1f)) { Text(strings.pushToWatch) }
                    }
                    state.watchfaceUploadProgress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.utilities, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = { bleManager.findWatch() }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.NotificationsActive, null); Spacer(Modifier.padding(2.dp)); Text(strings.findWatch) }
                        FilledTonalButton(onClick = { bleManager.syncTime() }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.AccessTime, null); Spacer(Modifier.padding(2.dp)); Text(strings.syncTime) }
                    }
                    FilledTonalButton(onClick = { bleManager.enterRemoteCamera(true) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.CameraAlt, null); Spacer(Modifier.padding(3.dp)); Text(strings.remoteCamera) }
                    Text(strings.mediaControls, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = { bleManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) { Icon(Icons.Rounded.SkipPrevious, null) }
                        Button(onClick = { bleManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }) { Icon(Icons.Rounded.PlayArrow, null) }
                        FilledTonalButton(onClick = { bleManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }) { Icon(Icons.Rounded.SkipNext, null) }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.smartFeatures, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    WatchSwitchRow(strings.raiseToWake, strings.raiseToWakeSub, state.raiseToWake) { bleManager.setRaiseToWake(it) }
                    WatchSwitchRow(strings.format24h, strings.format24hSub, state.is24HourFormat) { bleManager.set24HourFormat(it) }
                    WatchSwitchRow(strings.sedentary, strings.sedentarySub, state.sedentaryReminder) { bleManager.setSedentaryReminder(it) }
                    WatchSwitchRow(strings.drinkWater, strings.drinkWaterSub, state.drinkWaterReminder) { bleManager.setDrinkWaterReminder(it) }
                    WatchSwitchRow(strings.dnd, strings.dndSub, state.dndEnabled) { bleManager.setDnd(it) }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Alarm, null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.alarms, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    state.alarms.forEach { alarm ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(alarm.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = {
                                val nextMin = (alarm.minute + 15) % 60
                                val nextHr = if (alarm.minute + 15 >= 60) (alarm.hour + 1) % 24 else alarm.hour
                                bleManager.updateAlarm(alarm.copy(hour = nextHr, minute = nextMin))
                            }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("+15m", style = MaterialTheme.typography.labelSmall) }
                            Spacer(Modifier.padding(4.dp))
                            Switch(checked = alarm.enabled, onCheckedChange = { bleManager.updateAlarm(alarm.copy(enabled = it)) })
                        }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.favoriteContacts, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    FilledTonalButton(onClick = { onRequestPermissions(); contactPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Contacts, null); Spacer(Modifier.padding(3.dp)); Text(strings.pickFromPhone)
                    }
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text(strings.contactName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text(strings.phoneNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        if (contactName.isNotBlank() && contactPhone.isNotBlank()) {
                            bleManager.addAndPushContact(contactName.trim(), contactPhone.trim())
                            Toast.makeText(context, "✓ ${contactName.trim()}", Toast.LENGTH_SHORT).show()
                            contactName = ""; contactPhone = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.PersonAdd, null); Spacer(Modifier.padding(3.dp)); Text(strings.syncContact) }
                    state.favoriteContacts.forEach { fc ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fc.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(fc.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { bleManager.removeFavoriteContact(fc.id) }) { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.QrCode2, null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.qrCards, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedTextField(value = qrTitle, onValueChange = { qrTitle = it }, label = { Text(strings.qrLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = qrContent, onValueChange = { qrContent = it }, label = { Text(strings.qrContent) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FilledTonalButton(onClick = {
                        if (qrTitle.isNotBlank() && qrContent.isNotBlank()) {
                            bleManager.addQrCard(qrTitle.trim(), qrContent.trim()); qrTitle = ""; qrContent = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.padding(2.dp)); Text(strings.saveQr) }
                    state.qrCards.forEach { qr ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(qr.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(qr.content, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { bleManager.removeQrCard(qr.id) }) { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        if (state.savedWatches.isNotEmpty()) {
            item {
                LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.savedWatches, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        state.savedWatches.forEach { w ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(w.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${w.modelTag} • ${w.address}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FilledTonalButton(onClick = { bleManager.connect(w.address, w.name) }) { Text(strings.connect) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
