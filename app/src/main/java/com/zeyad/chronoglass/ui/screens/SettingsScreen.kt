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
import com.zeyad.chronoglass.ui.i18n.AppStrings
import dev.chrisbanes.haze.HazeState

@Composable
fun SettingsScreen(
    state: WatchUiState, strings: AppStrings, bleManager: BleWatchManager, hazeState: HazeState,
    darkTheme: Boolean, onToggleTheme: (Boolean) -> Unit,
    isArabic: Boolean, onToggleArabic: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var showGattLab by remember { mutableStateOf(false) }
    var hexInput by remember { mutableStateOf("AB 00 03 FF 71 80") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground) }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSwitchRow(strings.arabicLanguage, strings.arabicLanguageSub, isArabic, onToggleArabic)
                    SettingsSwitchRow(strings.darkMode, strings.darkModeSub, darkTheme, onToggleTheme)
                    SettingsSwitchRow(strings.autoSync, strings.autoSyncSub, state.autoSyncEnabled) { bleManager.setAutoSyncEnabled(it) }
                    SettingsSwitchRow(strings.autoReconnect, strings.autoReconnectSub, state.autoReconnectEnabled) { bleManager.setAutoReconnect(it) }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.systemBt, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply { data = Uri.parse("package:${context.packageName}") }) } }, modifier = Modifier.weight(1f)) { Text(strings.batteryFix) }
                        FilledTonalButton(onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }, modifier = Modifier.weight(1f)) { Text(strings.callAudioBt) }
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSwitchRow(strings.gattLab, strings.gattLabSub, showGattLab) { showGattLab = it }
                    if (showGattLab) {
                        Text("TX: ${state.activeWriteCharUuid ?: "None"}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        OutlinedTextField(value = hexInput, onValueChange = { hexInput = it }, label = { Text("Hex Command") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { val ok = bleManager.sendRawHex(hexInput); Toast.makeText(context, if (ok) "Sent" else "Not connected", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text(strings.send) }
                            FilledTonalButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("ChronoGlass Dump", bleManager.exportDiagnosticsReport()))
                                Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.weight(1f)) { Text(strings.copyDump) }
                            OutlinedButton(onClick = { bleManager.clearLogs() }) { Text(strings.clear) }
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
                    Text("ChronoGlass v3.0.0", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("HK11 Pro Max & HK12 Pro Max • Liquid Glass Companion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ZeyadSaberDev"))) }) { Text("github.com/ZeyadSaberDev") }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
