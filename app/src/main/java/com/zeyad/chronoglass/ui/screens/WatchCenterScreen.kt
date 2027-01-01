package com.zeyad.chronoglass.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.ConnectionStatus
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import com.zeyad.chronoglass.ui.components.WatchBezelPreview
import dev.chrisbanes.haze.HazeState

@Composable
fun WatchCenterScreen(
    state: WatchUiState, bleManager: BleWatchManager, hazeState: HazeState,
    darkTheme: Boolean, onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    var selectedPreset by remember { mutableIntStateOf(0) }
    var customBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showAllBleDevices by remember { mutableStateOf(false) }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                customBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ -> d.isMutableRequired = true }
                } else { @Suppress("DEPRECATION") MediaStore.Images.Media.getBitmap(context.contentResolver, uri) }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("My Watch", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text("HK11 Pro Max & HK12 Pro Max • WearFit Clean-Room Control", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    WatchBezelPreview(selectedPreset, customBitmap, state.batteryPercent, state.steps)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.connectedName ?: "Not Connected", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${state.connectedModel.chipset}\n${state.firmwareVersion} • MTU ${state.negotiatedMtu}B", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(state.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        if (state.status == ConnectionStatus.READY) {
                            OutlinedButton(onClick = { bleManager.disconnect() }, modifier = Modifier.fillMaxWidth()) { Text("Disconnect") }
                        } else {
                            Button(onClick = { onRequestPermissions(); if (state.status == ConnectionStatus.SCANNING) bleManager.stopScan() else bleManager.startScan() }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.BluetoothSearching, null); Spacer(Modifier.padding(3.dp))
                                Text(if (state.status == ConnectionStatus.SCANNING) "Stop" else "Scan HK")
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
                            Text("Nearby Watches (${filtered.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            OutlinedButton(onClick = { showAllBleDevices = !showAllBleDevices }) { Text(if (showAllBleDevices) "HK Only" else "Show All") }
                        }
                        if (filtered.isEmpty()) Text("No HK11/HK12 watch advertising yet. Wake the watch screen or tap 'Show All'.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        filtered.forEach { dev ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (dev.isHkWearFit) "${dev.name} ★" else dev.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${dev.address} • ${dev.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(onClick = { bleManager.connect(dev.address, dev.name) }) { Text("Pair") }
                            }
                        }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Watch Face Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(state.watchfaceStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("Titanium", "Ocean", "Emerald", "Obsidian").forEachIndexed { idx, label ->
                            FilledTonalButton(onClick = { selectedPreset = idx; customBitmap = null }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                                Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Image, null); Spacer(Modifier.padding(3.dp)); Text("Pick Photo")
                        }
                        Button(onClick = {
                            val bmp = customBitmap
                            if (bmp != null) bleManager.uploadCustomWatchface(bmp) else Toast.makeText(context, "Pick a photo first", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.weight(1f)) { Text("Push to Watch") }
                    }
                    state.watchfaceUploadProgress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Watch Utilities", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = { bleManager.findWatch() }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.NotificationsActive, null); Spacer(Modifier.padding(2.dp)); Text("Find Watch") }
                        FilledTonalButton(onClick = { bleManager.syncTime() }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.AccessTime, null); Spacer(Modifier.padding(2.dp)); Text("Sync Time") }
                    }
                    FilledTonalButton(onClick = { bleManager.enterRemoteCamera(true) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.CameraAlt, null); Spacer(Modifier.padding(3.dp)); Text("Trigger Watch Remote Camera") }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Smart Watch Features", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    WatchSwitchRow("Raise Wrist to Wake", "Turn on AMOLED when lifting arm", state.raiseToWake) { bleManager.setRaiseToWake(it) }
                    WatchSwitchRow("24-Hour Clock Format", "Off uses 12-hour AM/PM format", state.is24HourFormat) { bleManager.set24HourFormat(it) }
                    WatchSwitchRow("Sedentary Reminder", "Remind every 60 min (9 AM - 9 PM)", state.sedentaryReminder) { bleManager.setSedentaryReminder(it) }
                    WatchSwitchRow("Drink Water Reminder", "Periodic hydration nudges", state.drinkWaterReminder) { bleManager.setDrinkWaterReminder(it) }
                    WatchSwitchRow("Do Not Disturb", "Mute watch alerts (11 PM - 7 AM)", state.dndEnabled) { bleManager.setDnd(it) }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Alarm, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Watch Alarms", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    state.alarms.forEach { alarm ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(String.format("%02d:%02d", alarm.hour, alarm.minute), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(alarm.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = alarm.enabled, onCheckedChange = { bleManager.toggleAlarm(alarm, it) })
                        }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Push Favorite Contact to Watch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text("Contact Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        if (contactName.isNotBlank() && contactPhone.isNotBlank()) {
                            bleManager.pushContact(contactName.trim(), contactPhone.trim())
                            Toast.makeText(context, "Contact pushed to watch", Toast.LENGTH_SHORT).show()
                            contactName = ""; contactPhone = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.PersonAdd, null); Spacer(Modifier.padding(3.dp)); Text("Sync Contact to Watch Dialer") }
                }
            }
        }
        if (state.savedWatches.isNotEmpty()) {
            item {
                LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Saved Watches (Quick Switch)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        state.savedWatches.forEach { w ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(w.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${w.modelTag} • ${w.address}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FilledTonalButton(onClick = { bleManager.connect(w.address, w.name) }) { Text("Connect") }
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
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
