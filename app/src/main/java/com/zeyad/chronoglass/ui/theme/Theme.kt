package com.zeyad.chronoglass.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Domain-tailored Titanium & Ceramic palette (zero generic purple/neon)
val ObsidianCanvas = Color(0xFF0A0D12)
val ObsidianSurface = Color(0xFF141A22)
val TitaniumSilver = Color(0xFFD8DEE9)
val VitalityEmerald = Color(0xFF10B981)
val WarmAmber = Color(0xFFF59E0B)
val CrimsonPulse = Color(0xFFEF4444)

val CeramicCanvas = Color(0xFFF3F6FA)
val CeramicSurface = Color(0xFFFFFFFF)
val SlateInk = Color(0xFF0F172A)
val SteelMuted = Color(0xFF475569)

private val DarkColors = darkColorScheme(
    primary = VitalityEmerald,
    onPrimary = Color(0xFF042015),
    secondary = TitaniumSilver,
    onSecondary = ObsidianCanvas,
    tertiary = WarmAmber,
    background = ObsidianCanvas,
    onBackground = Color(0xFFF1F5F9),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E2633),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    background = CeramicCanvas,
    onBackground = SlateInk,
    surface = CeramicSurface,
    onSurface = SlateInk,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = SteelMuted
)

@Composable
fun ChronoGlassTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
