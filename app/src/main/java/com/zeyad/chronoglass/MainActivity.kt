package com.zeyad.chronoglass

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.zeyad.chronoglass.ui.components.AmbientWatchBackdrop
import com.zeyad.chronoglass.ui.components.LiquidGlassNavBar
import com.zeyad.chronoglass.ui.components.NavDestination
import com.zeyad.chronoglass.ui.i18n.stringsFor
import com.zeyad.chronoglass.ui.screens.HealthHomeScreen
import com.zeyad.chronoglass.ui.screens.NotificationsScreen
import com.zeyad.chronoglass.ui.screens.SettingsScreen
import com.zeyad.chronoglass.ui.screens.WatchCenterScreen
import com.zeyad.chronoglass.ui.theme.ChronoGlassTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = ChronoGlassApp.instance
        val bleManager = app.bleManager
        val database = app.database

        setContent {
            var darkTheme by remember { mutableStateOf(database.getPref("dark_theme", "0") == "1") }
            var isArabic by remember { mutableStateOf(database.getPref("lang_ar", "1") == "1") }
            var selectedTab by remember { mutableStateOf("watch") }
            val state by bleManager.state.collectAsState()
            val strings = remember(isArabic) { stringsFor(isArabic) }

            val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
            val requestAllPermissions = {
                val perms = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(Manifest.permission.BLUETOOTH_SCAN); add(Manifest.permission.BLUETOOTH_CONNECT)
                    } else add(Manifest.permission.ACCESS_FINE_LOCATION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
                    add(Manifest.permission.READ_CONTACTS)
                    add(Manifest.permission.READ_PHONE_STATE)
                    add(Manifest.permission.READ_CALL_LOG)
                }.toTypedArray()
                permissionLauncher.launch(perms)
            }

            val destinations = remember(strings) {
                listOf(
                    NavDestination("home", strings.tabHealth, Icons.Rounded.Favorite),
                    NavDestination("watch", strings.tabWatch, Icons.Rounded.Watch),
                    NavDestination("alerts", strings.tabAlerts, Icons.Rounded.Notifications),
                    NavDestination("settings", strings.tabSettings, Icons.Rounded.Settings)
                )
            }

            ChronoGlassTheme(darkTheme = darkTheme, isRtl = isArabic) {
                val hazeState = rememberHazeState()
                val layerBackdrop = rememberLayerBackdrop()

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize().layerBackdrop(layerBackdrop).hazeSource(hazeState)) {
                        AmbientWatchBackdrop(darkTheme = darkTheme)
                        when (selectedTab) {
                            "home" -> HealthHomeScreen(state, strings, bleManager, hazeState, darkTheme, {
                                darkTheme = !darkTheme; database.setPref("dark_theme", if (darkTheme) "1" else "0")
                            }, { selectedTab = "watch" })
                            "watch" -> WatchCenterScreen(state, strings, bleManager, hazeState, darkTheme, requestAllPermissions)
                            "alerts" -> NotificationsScreen(state, strings, database, bleManager, hazeState, darkTheme)
                            "settings" -> SettingsScreen(
                                state, strings, bleManager, hazeState, darkTheme,
                                onToggleTheme = { darkTheme = it; database.setPref("dark_theme", if (it) "1" else "0") },
                                isArabic = isArabic,
                                onToggleArabic = { isArabic = it; database.setPref("lang_ar", if (it) "1" else "0") }
                            )
                        }
                    }
                    LiquidGlassNavBar(
                        backdrop = layerBackdrop, darkTheme = darkTheme, destinations = destinations,
                        selectedId = selectedTab, onSelect = { selectedTab = it },
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    )
                }
            }
        }
    }
}
