package com.zeyad.chronoglass.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

val VitalityEmerald = Color(0xFF0EA571)
val ActiveCoral = Color(0xFFEF4444)
val SolarAmber = Color(0xFFF59E0B)
val OceanCyan = Color(0xFF0284C7)

private val LightColors = lightColorScheme(
    primary = Color(0xFF059669), onPrimary = Color.White,
    secondary = Color(0xFF1E293B), onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    background = Color(0xFFF2F5F9), onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0), onSurfaceVariant = Color(0xFF475569)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF10B981), onPrimary = Color(0xFF032217),
    secondary = Color(0xFFD8DEE9), onSecondary = Color(0xFF0B0E14),
    tertiary = Color(0xFFF59E0B),
    background = Color(0xFF090C11), onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF121822), onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B), onSurfaceVariant = Color(0xFF94A3B8)
)

@Composable
fun ChronoGlassTheme(darkTheme: Boolean = false, isRtl: Boolean = true, content: @Composable () -> Unit) {
    val scheme = if (darkTheme) DarkColors else LightColors
    val layoutDir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalContentColor provides scheme.onBackground,
            LocalLayoutDirection provides layoutDir
        ) {
            content()
        }
    }
}
