package com.zeyad.chronoglass.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * Ambient titanium/ceramic gradient canvas behind Liquid Glass surfaces
 * so refraction lenses and specular rims have real light depth to bend.
 */
@Composable
fun AmbientWatchBackdrop(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val brush = remember(darkTheme) {
        if (darkTheme) {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF13262F),
                    Color(0xFF0E1621),
                    Color(0xFF090C11)
                )
            )
        } else {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE3F2EE),
                    Color(0xFFEDF2F7),
                    Color(0xFFF6F8FB)
                )
            )
        }
    }
    Box(modifier = modifier.fillMaxSize().background(brush))
}

/**
 * Optical Liquid Glass Card powered by Haze 2 Glass (hazeGlass) with crisp specular rim highlight
 * and high-contrast foreground legibility across Light & Dark themes.
 */
@Composable
fun LiquidGlassCard(
    hazeState: HazeState,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceTint = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.62f)
    val rimColor = if (darkTheme) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f)

    val glassStyle = remember(surfaceTint, shape) {
        GlassStyle.regular.then {
            tint(surfaceTint)
            shape(shape)
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Backdrop(hazeState),
                style = glassStyle
            )
            .border(width = 1.dp, color = rimColor, shape = shape)
            .padding(16.dp),
        content = content
    )
}

data class NavDestination(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating Optical Liquid Glass Navigation Pill powered by Kyant0 AndroidLiquidGlass (Backdrop 2.0.2)
 * with true RuntimeShader lens refraction on Android 13+ and graceful fallback on older APIs.
 */
@Composable
fun LiquidGlassNavBar(
    backdrop: Backdrop,
    darkTheme: Boolean,
    destinations: List<NavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(32.dp)
    val surfaceTint = if (darkTheme) Color(0xFF141B24).copy(alpha = 0.58f) else Color.White.copy(alpha = 0.68f)
    val borderColor = if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.90f)

    val backdropModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { pillShape },
            effects = {
                vibrancy()
                blur(8.dp.toPx())
                lens(refractionHeight = 16.dp.toPx(), refractionAmount = 24.dp.toPx())
            },
            onDrawSurface = { drawRect(surfaceTint) }
        )
    } else {
        Modifier.background(surfaceTint, pillShape)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(68.dp)
            .clip(pillShape)
            .then(backdropModifier)
            .border(1.dp, borderColor, pillShape)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        destinations.forEach { dest ->
            val selected = dest.id == selectedId
            val activeTint = MaterialTheme.colorScheme.primary
            val inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onSelect(dest.id) }
                    .background(
                        if (selected) activeTint.copy(alpha = if (darkTheme) 0.18f else 0.14f)
                        else Color.Transparent
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = dest.label,
                    tint = if (selected) activeTint else inactiveTint
                )
                Text(
                    text = dest.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) activeTint else inactiveTint
                )
            }
        }
    }
}
