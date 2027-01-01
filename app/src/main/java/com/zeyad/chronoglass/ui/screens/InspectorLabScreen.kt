package com.zeyad.chronoglass.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
fun InspectorLabScreen(
    state: WatchUiState,
    bleManager: BleWatchManager,
    hazeState: HazeState,
    darkTheme: Boolean
) {
    val context = LocalContext.current
    var hexInput by remember { mutableStateOf("AB 00 03 FF 71 80") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "BLE GATT Inspector & Lab",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Inspect exact HK11/HK12 Pro Max UUIDs, send raw hex frames, and copy full GATT dump.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Raw Hex Command Sender
        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Active TX: ${state.activeWriteCharUuid ?: "Not Selected"}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it },
                        label = { Text("Raw Hex Payload") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val ok = bleManager.sendRawHex(hexInput)
                            Toast.makeText(
                                context,
                                if (ok) "Packet queued" else "Invalid hex or no TX char",
                                Toast.LENGTH_SHORT
                            ).show()
                        }) {
                            Text("Send Hex")
                        }
                        FilledTonalButton(onClick = {
                            val report = bleManager.exportDiagnosticsReport()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("ChronoGlass GATT Dump", report))
                            Toast.makeText(context, "Full GATT & Log dump copied!", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Copy GATT Dump")
                        }
                        OutlinedButton(onClick = { bleManager.clearLogs() }) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        // Discovered GATT Characteristics
        if (state.discoveredCharacteristics.isNotEmpty()) {
            item {
                Text(
                    text = "Discovered GATT Characteristics (${state.discoveredCharacteristics.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(state.discoveredCharacteristics) { ch ->
                LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "CHR: ${ch.charUuid}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SVC: ${ch.serviceUuid}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val flags = buildList {
                                if (ch.canRead) add("READ")
                                if (ch.canWrite) add("WRITE")
                                if (ch.canWriteNoResponse) add("WNR")
                                if (ch.canNotify) add("NOTIFY")
                                if (ch.canIndicate) add("INDICATE")
                            }.joinToString(" • ")
                            Text(flags, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            if (ch.canWrite || ch.canWriteNoResponse) {
                                OutlinedButton(onClick = { bleManager.selectWriteCharacteristic(ch.charUuid) }) {
                                    Text("Use TX")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Packet Log
        item {
            Text(
                text = "Live TX / RX Packet Stream (${state.packetLogs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        items(state.packetLogs.take(40)) { log ->
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "[${log.direction}] ${log.note}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (log.hexPayload.isNotBlank()) {
                        Text(
                            text = log.hexPayload,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
