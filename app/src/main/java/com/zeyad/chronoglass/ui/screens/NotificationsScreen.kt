package com.zeyad.chronoglass.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.data.WatchDatabase
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import dev.chrisbanes.haze.HazeState

@Composable
fun NotificationsScreen(
    database: WatchDatabase,
    bleManager: BleWatchManager,
    hazeState: HazeState,
    darkTheme: Boolean
) {
    val context = LocalContext.current
    var filters by remember { mutableStateOf(database.getAppFilters()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Watch Notifications",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Forward Arabic & English alerts directly to HK11 / HK12 Pro Max.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notification Access", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }) {
                            Text("Grant Access")
                        }
                        FilledTonalButton(onClick = {
                            bleManager.pushNotification(
                                "com.whatsapp",
                                "ChronoGlass",
                                "تجربة إشعار عربي شغال 100%"
                            )
                        }) {
                            Text("Test Alert")
                        }
                    }
                }
            }
        }

        items(filters, key = { it.first }) { (pkg, label, enabled) ->
            LiquidGlassCard(hazeState = hazeState, darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(label, fontWeight = FontWeight.Medium)
                        Text(
                            pkg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { checked ->
                            database.setAppFilterEnabled(pkg, checked)
                            filters = database.getAppFilters()
                        }
                    )
                }
            }
        }
    }
}
