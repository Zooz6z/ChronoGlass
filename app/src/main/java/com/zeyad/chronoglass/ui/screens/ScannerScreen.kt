package com.zeyad.chronoglass.ui.screens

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.ConnectionStatus
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import dev.chrisbanes.haze.HazeState

@Composable
fun ScannerScreen(
    state: WatchUiState,
    bleManager: BleWatchManager,
    hazeState: HazeState,
    darkTheme: Boolean,
    onRequestPermissions: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "BLE Watch Scanner",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Detects HK11 Pro Max, HK12 Pro Max & SF32LB525 devices automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    onRequestPermissions()
                    if (state.status == ConnectionStatus.SCANNING) bleManager.stopScan()
                    else bleManager.startScan()
                }) {
                    Text(if (state.status == ConnectionStatus.SCANNING) "Stop Scan" else "Start BLE Scan")
                }
            }
        }

        items(state.scannedDevices, key = { it.address }) { dev ->
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (dev.isLikelyHkWatch) "${dev.name} ★" else dev.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${dev.address} • ${dev.rssi} dBm • ${dev.model.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(onClick = { bleManager.connect(dev.address, dev.name) }) {
                        Text("Pair")
                    }
                }
            }
        }
    }
}
