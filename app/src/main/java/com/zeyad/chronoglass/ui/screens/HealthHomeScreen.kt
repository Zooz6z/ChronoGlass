package com.zeyad.chronoglass.ui.screens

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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.ConnectionStatus
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.ui.components.ActivityRingsCanvas
import com.zeyad.chronoglass.ui.components.ChronoGlassBrandMark
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import com.zeyad.chronoglass.ui.i18n.AppStrings
import com.zeyad.chronoglass.ui.theme.ActiveCoral
import com.zeyad.chronoglass.ui.theme.OceanCyan
import com.zeyad.chronoglass.ui.theme.SolarAmber
import com.zeyad.chronoglass.ui.theme.VitalityEmerald
import dev.chrisbanes.haze.HazeState
import java.util.Locale

@Composable
fun HealthHomeScreen(
    state: WatchUiState, strings: AppStrings, bleManager: BleWatchManager, hazeState: HazeState,
    darkTheme: Boolean, onToggleTheme: () -> Unit, onGoToWatch: () -> Unit
) {
    val distanceKm = String.format(Locale.US, "%.2f", state.steps * 0.00075f)
    val estKcal = if (state.calories > 0) state.calories else (state.steps * 0.04f).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChronoGlassBrandMark()
                    Column {
                        Text(strings.appTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            if (state.status == ConnectionStatus.READY) "${state.connectedName} • ${state.batteryPercent}%"
                            else strings.watchSubtitle,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onToggleTheme) {
                    Icon(if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "Theme", tint = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    ActivityRingsCanvas(state.steps / 10000f, estKcal / 500f, (state.steps * 0.00075f) / 6f)
                    Column(modifier = Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RingStatLine(strings.steps, "${state.steps} / 10,000", ActiveCoral)
                        RingStatLine(strings.calories, "$estKcal kcal", VitalityEmerald)
                        RingStatLine(strings.distance, "$distanceKm km", OceanCyan)
                        FilledTonalButton(onClick = { if (state.status == ConnectionStatus.READY) { bleManager.syncHealth(); bleManager.requestBattery() } else onGoToWatch() }) {
                            Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.padding(3.dp))
                            Text(if (state.status == ConnectionStatus.READY) strings.syncNow else strings.connectWatch)
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HealthMetricCard(hazeState, darkTheme, strings.heartRate, if (state.heartRateBpm > 0) "${state.heartRateBpm} bpm" else "-- bpm", ActiveCoral, Icons.Rounded.Favorite, strings.measure, { bleManager.measureHeartRate() }, Modifier.weight(1f))
                HealthMetricCard(hazeState, darkTheme, strings.bloodOxygen, if (state.spo2Percent > 0) "${state.spo2Percent}%" else "--%", OceanCyan, Icons.Rounded.Air, strings.measure, { bleManager.measureSpo2() }, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HealthMetricCard(hazeState, darkTheme, strings.bloodPressure, if (state.bpSystolic > 0) "${state.bpSystolic}/${state.bpDiastolic}" else "--/--", SolarAmber, Icons.Rounded.MonitorHeart, strings.measure, { bleManager.measureBloodPressure() }, Modifier.weight(1f))
                HealthMetricCard(hazeState, darkTheme, strings.weather, state.weatherTempC?.let { "${it}°C" } ?: "--°C", VitalityEmerald, Icons.Rounded.Cloud, strings.sync, { bleManager.syncWeatherNow() }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RingStatLine(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun HealthMetricCard(
    hazeState: HazeState, darkTheme: Boolean, title: String, value: String, accent: Color,
    icon: ImageVector, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier
) {
    LiquidGlassCard(hazeState, darkTheme, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, tint = accent)
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            FilledTonalButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
        }
    }
}
