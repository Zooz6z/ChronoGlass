package com.zeyad.chronoglass.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.ConnectionStatus
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.data.WeatherRepository
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    state: WatchUiState,
    bleManager: BleWatchManager,
    hazeState: HazeState,
    darkTheme: Boolean,
    onOpenScanner: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var weatherStatus by remember { mutableStateOf("Sync Local Weather") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "ChronoGlass",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Clean-Room Companion for HK11 & HK12 Pro Max",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Watch Hero Card
        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Watch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = state.connectedName ?: "No Watch Connected",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${state.connectedModel.chipset} • ${state.connectedModel.resolution}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = if (state.status == ConnectionStatus.READY) "${state.batteryPercent}%" else state.status.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (state.status == ConnectionStatus.READY) {
                            OutlinedButton(onClick = { bleManager.disconnect() }) {
                                Text("Disconnect")
                            }
                            FilledTonalButton(onClick = { bleManager.syncTime() }) {
                                Icon(Icons.Rounded.AccessTime, contentDescription = null)
                                Spacer(Modifier.padding(3.dp))
                                Text("Sync Time")
                            }
                        } else {
                            Button(onClick = onOpenScanner) {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                                Spacer(Modifier.padding(3.dp))
                                Text("Scan & Pair Watch")
                            }
                        }
                    }
                }
            }
        }

        // Health Metrics Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricGlassTile(
                    hazeState = hazeState,
                    darkTheme = darkTheme,
                    title = "Steps",
                    value = "${state.steps}",
                    icon = Icons.Rounded.DirectionsWalk,
                    modifier = Modifier.weight(1f)
                )
                MetricGlassTile(
                    hazeState = hazeState,
                    darkTheme = darkTheme,
                    title = "Heart Rate",
                    value = if (state.heartRateBpm > 0) "${state.heartRateBpm} bpm" else "--",
                    icon = Icons.Rounded.Favorite,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricGlassTile(
                    hazeState = hazeState,
                    darkTheme = darkTheme,
                    title = "Battery",
                    value = "${state.batteryPercent}%",
                    icon = Icons.Rounded.BatteryChargingFull,
                    modifier = Modifier.weight(1f)
                )
                MetricGlassTile(
                    hazeState = hazeState,
                    darkTheme = darkTheme,
                    title = "MTU Link",
                    value = "${state.negotiatedMtu} B",
                    icon = Icons.Rounded.Watch,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Controls
        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Watch Controls",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { bleManager.findWatch() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.padding(3.dp))
                            Text("Find Watch")
                        }
                        FilledTonalButton(
                            onClick = { bleManager.measureHeartRate() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null)
                            Spacer(Modifier.padding(3.dp))
                            Text("Measure HR")
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                weatherStatus = "Fetching Open-Meteo..."
                                WeatherRepository.fetchCurrentWeather().fold(
                                    onSuccess = { w ->
                                        bleManager.pushWeather(w.temperatureC, w.conditionCode)
                                        weatherStatus = "Synced: ${w.temperatureC}°C (${w.description})"
                                    },
                                    onFailure = { weatherStatus = "Weather sync failed" }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text(weatherStatus)
                    }
                }
            }
        }

        // Saved Watches Quick Switcher (HK11 <-> HK12)
        if (state.savedWatches.isNotEmpty()) {
            item {
                LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Saved Watches (Quick Switch)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        state.savedWatches.forEach { w ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(w.name, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${w.modelTag} • ${w.address}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = { bleManager.connect(w.address, w.name) }) {
                                    Text("Connect")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricGlassTile(
    hazeState: HazeState,
    darkTheme: Boolean,
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
