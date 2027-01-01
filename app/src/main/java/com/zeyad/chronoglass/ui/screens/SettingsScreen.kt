package com.zeyad.chronoglass.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import dev.chrisbanes.haze.HazeState

@Composable
fun SettingsScreen(
    state: WatchUiState,
    bleManager: BleWatchManager,
    hazeState: HazeState,
    darkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Obsidian Dark Mode", fontWeight = FontWeight.Medium)
                            Text(
                                "Switch between Obsidian Titanium Dark & Frosted Ceramic Light",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = darkTheme, onCheckedChange = onToggleTheme)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Smart Auto-Reconnect", fontWeight = FontWeight.Medium)
                            Text(
                                "Exponential backoff reconnect when watch returns in range",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.autoReconnectEnabled,
                            onCheckedChange = { bleManager.setAutoReconnect(it) }
                        )
                    }
                }
            }
        }

        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("HyperOS / Android Background Stability", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Disable battery optimization so HyperOS never kills the BLE Foreground Service.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    }) {
                        Text("Ignore Battery Optimization")
                    }
                }
            }
        }

        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ChronoGlass v1.0.0", fontWeight = FontWeight.Bold)
                    Text(
                        "Open Clean-Room Companion for HK11 Pro Max & HK12 Pro Max (SF32LB525)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ZeyadSaberDev")))
                    }) {
                        Text("github.com/ZeyadSaberDev")
                    }
                }
            }
        }
    }
}
