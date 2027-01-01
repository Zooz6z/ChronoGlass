package com.zeyad.chronoglass.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.zeyad.chronoglass.ui.theme.ActiveCoral
import com.zeyad.chronoglass.ui.theme.OceanCyan
import com.zeyad.chronoglass.ui.theme.VitalityEmerald
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AmbientWatchBackdrop(darkTheme: Boolean, modifier: Modifier = Modifier) {
    val brush = remember(darkTheme) {
        if (darkTheme) Brush.linearGradient(listOf(Color(0xFF0B161E), Color(0xFF0A0E15), Color(0xFF0D1B18)))
        else Brush.linearGradient(listOf(Color(0xFFE6F4F1), Color(0xFFF3F6FA), Color(0xFFEBF1F8)))
    }
    Box(modifier = modifier.fillMaxSize().background(brush))
}

@Composable
fun LiquidGlassCard(
    hazeState: HazeState,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceTint = if (darkTheme) Color(0xFF141C27).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    val rimColor = if (darkTheme) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.95f)
    val glassStyle = remember(surfaceTint, shape) { GlassStyle.regular.then { tint(surfaceTint); shape(shape) } }

    Box(
        modifier = modifier
            .clip(shape)
            .hazeGlass(input = HazeInput.Backdrop(hazeState), style = glassStyle)
            .border(width = 1.dp, color = rimColor, shape = shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun ActivityRingsCanvas(stepsProgress: Float, caloriesProgress: Float, distanceProgress: Float, modifier: Modifier = Modifier.size(120.dp)) {
    Canvas(modifier = modifier) {
        val stroke = 11.dp.toPx(); val gap = 4.dp.toPx()
        listOf(
            Triple(ActiveCoral, stepsProgress.coerceIn(0.04f, 1f), 0f),
            Triple(VitalityEmerald, caloriesProgress.coerceIn(0.04f, 1f), stroke + gap),
            Triple(OceanCyan, distanceProgress.coerceIn(0.04f, 1f), (stroke + gap) * 2)
        ).forEach { (color, progress, inset) ->
            val topLeft = Offset(inset + stroke / 2f, inset + stroke / 2f)
            val arcSize = Size(size.width - (inset + stroke / 2f) * 2, size.height - (inset + stroke / 2f) * 2)
            drawArc(color.copy(alpha = 0.18f), -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * progress, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun WatchBezelPreview(presetIndex: Int, customBitmap: Bitmap?, batteryPercent: Int, steps: Int, modifier: Modifier = Modifier) {
    val timeText = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val dateText = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()) }
    val bgBrush = when (presetIndex) {
        0 -> Brush.verticalGradient(listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)))
        1 -> Brush.verticalGradient(listOf(Color(0xFF141E30), Color(0xFF243B55)))
        2 -> Brush.verticalGradient(listOf(Color(0xFF064E3B), Color(0xFF047857)))
        else -> Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
    }
    Box(
        modifier = modifier
            .size(width = 136.dp, height = 166.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xFF27303F))
            .border(3.dp, Color(0xFF94A3B8), RoundedCornerShape(32.dp))
            .padding(6.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        if (customBitmap != null) {
            Image(customBitmap.asImageBitmap(), "Custom Watchface", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(dateText, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(timeText, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("⚡ $batteryPercent% • $steps", color = Color(0xFF6EE7B7), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

data class NavDestination(val id: String, val label: String, val icon: ImageVector)

@Composable
fun LiquidGlassNavBar(
    backdrop: Backdrop, darkTheme: Boolean, destinations: List<NavDestination>,
    selectedId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(32.dp)
    val surfaceTint = if (darkTheme) Color(0xFF131B26).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.80f)
    val borderColor = if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.95f)
    val backdropModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.drawBackdrop(
            backdrop = backdrop, shape = { pillShape },
            effects = { vibrancy(); blur(8.dp.toPx()); lens(16.dp.toPx(), 24.dp.toPx()) },
            onDrawSurface = { drawRect(surfaceTint) }
        )
    } else Modifier.background(surfaceTint, pillShape)

    Row(
        modifier = modifier
            .fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(68.dp)
            .clip(pillShape).then(backdropModifier).border(1.dp, borderColor, pillShape).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        destinations.forEach { dest ->
            val selected = dest.id == selectedId
            val activeTint = MaterialTheme.colorScheme.primary
            val inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp)).clickable { onSelect(dest.id) }
                    .background(if (selected) activeTint.copy(alpha = if (darkTheme) 0.22f else 0.14f) else Color.Transparent)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(dest.icon, dest.label, tint = if (selected) activeTint else inactiveTint)
                Text(dest.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) activeTint else inactiveTint)
            }
        }
    }
}
