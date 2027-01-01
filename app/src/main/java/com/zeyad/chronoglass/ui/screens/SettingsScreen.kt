package com.zeyad.chronoglass.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import dev.chrisbanes.haze.HazeState

@Composable
fun SettingsScreen(state: WatchUiState, bleManager: BleWatchManager, hazeState: HazeState, darkTheme: Boolean, onToggleTheme: (Boolean) -> Unit) {
    val context = LocalContext.current
    var showGattLab by remember { mutableStateOf(false) }
    var hexInput by remember { mutableStateOf("AB 00 03 FF 71 80") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground) }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Obsidian Dark Mode", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Off = Frosted Ceramic Light • On = Obsidian Titanium Dark", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = darkTheme, onCheckedChange = onToggleTheme)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Smart Auto-Reconnect", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Auto-reconnects when HK11 / HK12 returns in range", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = state.autoReconnectEnabled, onCheckedChange = { bleManager.setAutoReconnect(it) })
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System & Bluetooth Calling", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply { data = Uri.parse("package:${context.packageName}") }) } }, modifier = Modifier.weight(1f)) { Text("Battery Fix") }
                        FilledTonalButton(onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }, modifier = Modifier.weight(1f)) { Text("Call Audio BT") }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Developer BLE GATT Lab", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Send raw WearFit hex frames & copy GATT diagnostics", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = showGattLab, onCheckedChange = { showGattLab = it })
                    }
                    if (showGattLab) {
                        Text("TX: ${state.activeWriteCharUuid ?: "None"}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        OutlinedTextField(value = hexInput, onValueChange = { hexInput = it }, label = { Text("Raw Hex Command") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { val ok = bleManager.sendRawHex(hexInput); Toast.makeText(context, if (ok) "Sent" else "Connect watch first", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text("Send") }
                            FilledTonalButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("ChronoGlass Dump", bleManager.exportDiagnosticsReport()))
                                Toast.makeText(context, "Dump copied!", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.weight(1f)) { Text("Copy Dump") }
                            OutlinedButton(onClick = { bleManager.clearLogs() }) { Text("Clear") }
                        }
                    }
                }
            }
        }
        if (showGattLab) {
            items(state.packetLogs.take(20)) { log ->
                LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("[${log.direction}] ${log.note}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        if (log.hexPayload.isNotBlank()) Text(log.hexPayload, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ChronoGlass v2.0.0", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("Clean-Room WearFit Replacement for HK11 & HK12 Pro Max", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ZeyadSaberDev"))) }) { Text("github.com/ZeyadSaberDev") }
                }
            }
        }
    }
}
