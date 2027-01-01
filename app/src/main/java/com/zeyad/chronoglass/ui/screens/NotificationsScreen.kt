package com.zeyad.chronoglass.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.ble.WatchUiState
import com.zeyad.chronoglass.data.WatchDatabase
import com.zeyad.chronoglass.ui.components.LiquidGlassCard
import com.zeyad.chronoglass.ui.i18n.AppStrings
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

private fun drawableToBitmap(drawable: Drawable): ImageBitmap? = runCatching {
    if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap.asImageBitmap()
    val w = drawable.intrinsicWidth.coerceIn(48, 96)
    val h = drawable.intrinsicHeight.coerceIn(48, 96)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bmp.asImageBitmap()
}.getOrNull()

@Composable
fun NotificationsScreen(
    state: WatchUiState, strings: AppStrings, database: WatchDatabase,
    bleManager: BleWatchManager, hazeState: HazeState, darkTheme: Boolean
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var allApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var enabledPkgs by remember { mutableStateOf(database.getEnabledPackages()) }

    LaunchedEffect(Unit) {
        allApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
            val launchable = pm.queryIntentActivities(mainIntent, 0)
            launchable
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    val label = ri.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
                    val icon = runCatching { drawableToBitmap(ri.loadIcon(pm)) }.getOrNull()
                    InstalledAppItem(pkg, label, icon)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }
    }

    val filteredApps = remember(allApps, searchQuery, enabledPkgs) {
        val q = searchQuery.trim().lowercase()
        val list = if (q.isEmpty()) allApps else allApps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        list.sortedByDescending { enabledPkgs.contains(it.packageName) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.alertsTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(strings.alertsSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.listenerCard, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }, modifier = Modifier.weight(1f)) { Text(strings.grantAccess) }
                        FilledTonalButton(onClick = { bleManager.pushNotification("com.whatsapp", "ChronoGlass", "تجربة إشعار عربي شغال 100%") }, modifier = Modifier.weight(1f)) { Text(strings.testAlert) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(strings.callerIdTitle, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(strings.callerIdSub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = state.callerIdEnabled, onCheckedChange = { bleManager.setCallerIdEnabled(it) })
                    }
                }
            }
        }
        item {
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("${strings.searchApps} (${allApps.size})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = {
                            database.setAllAppsEnabled(allApps.map { it.packageName }, true)
                            enabledPkgs = database.getEnabledPackages()
                        }, modifier = Modifier.weight(1f)) { Text(strings.enableAll) }
                        OutlinedButton(onClick = {
                            database.setAllAppsEnabled(allApps.map { it.packageName }, false)
                            enabledPkgs = database.getEnabledPackages()
                        }, modifier = Modifier.weight(1f)) { Text(strings.disableAll) }
                    }
                }
            }
        }
        items(filteredApps, key = { it.packageName }) { app ->
            val checked = enabledPkgs.contains(app.packageName)
            LiquidGlassCard(hazeState, darkTheme, Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    app.icon?.let { bmp ->
                        Image(bmp, app.label, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Switch(checked = checked, onCheckedChange = { isChecked ->
                        database.setAppFilterEnabled(app.packageName, isChecked)
                        enabledPkgs = database.getEnabledPackages()
                    })
                }
            }
        }
    }
}
