package com.example.sociomusic.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import androidx.palette.graphics.Palette
import com.example.sociomusic.data.AccentTheme

fun AccentTheme.accent() = Color(
    when (this) {
        AccentTheme.AMOLED -> 0xFFE6E6F0
        AccentTheme.CRIMSON -> 0xFFFF4D6D
        AccentTheme.VIOLET -> 0xFF9B7BFF
        AccentTheme.AQUA -> 0xFF3DDBD0
        AccentTheme.SAKURA -> 0xFFFFA7C4
    }
)

/** Палитра обложки: несколько выразительных оттенков для живого фона. */
@Composable
fun rememberCoverPalette(url: String?): List<Color> {
    val context = LocalContext.current
    val palette by produceState<List<Color>>(emptyList(), url) {
        value = emptyList()
        if (url == null) return@produceState
        val request = ImageRequest.Builder(context).data(url).size(180).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return@produceState
        val bitmap = result.image.toBitmap()
        val p = Palette.from(bitmap).maximumColorCount(12).generate()
        val colors = listOfNotNull(
            p.vibrantSwatch?.rgb, p.darkVibrantSwatch?.rgb,
            p.mutedSwatch?.rgb, p.lightVibrantSwatch?.rgb,
            p.dominantSwatch?.rgb, p.darkMutedSwatch?.rgb
        ).distinct().map { Color(it) }
        value = colors
    }
    return palette
}

@Composable
fun rememberCoverColor(url: String?): Color? = rememberCoverPalette(url).firstOrNull()

/** Переливающийся фон, построенный на реальных цветах текущей обложки. */
@Composable
fun CoverGradientBackground(url: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = rememberCoverPalette(url)
    val fallback = MaterialTheme.colorScheme.primary
    val c1 by animateColorAsState(palette.getOrNull(0) ?: fallback, tween(1100), label = "mesh-color-1")
    val c2 by animateColorAsState(palette.getOrNull(1) ?: Color(0xFF34234F), tween(1450), label = "mesh-color-2")
    val c3 by animateColorAsState(palette.getOrNull(2) ?: Color(0xFF142D42), tween(1750), label = "mesh-color-3")
    val transition = rememberInfiniteTransition(label = "cover-mesh")
    val phase by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "mesh-phase")
    Box(modifier.background(Color(0xFF08080A))) {
        Canvas(Modifier.matchParentSize()) {
            val radius = size.maxDimension * 0.88f
            drawCircle(
                Brush.radialGradient(listOf(c1.copy(alpha = 0.58f), c1.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * (0.18f + phase * 0.24f), size.height * 0.22f), radius = radius),
                radius = radius
            )
            drawCircle(
                Brush.radialGradient(listOf(c2.copy(alpha = 0.48f), c2.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * (0.84f - phase * 0.22f), size.height * 0.52f), radius = radius * 0.82f),
                radius = radius * 0.82f
            )
            drawCircle(
                Brush.radialGradient(listOf(c3.copy(alpha = 0.42f), c3.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.48f, size.height * (0.94f - phase * 0.30f)), radius = radius * 0.72f),
                radius = radius * 0.72f
            )
        }
        Box(Modifier.matchParentSize().background(Color(0xFF08080A).copy(alpha = 0.78f)))
        content()
    }
}

@Composable
fun Modifier.springPress(onClick: () -> Unit): Modifier {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(pressed) { if (pressed) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "spring-press"
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

@Composable
fun SocioTheme(accent: Color, amoled: Boolean, content: @Composable () -> Unit) {
    val bg = if (amoled) Color.Black else Color(0xFF08080A)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondaryContainer = accent.copy(alpha = 0.22f), onSecondaryContainer = Color.White,
            background = bg, surface = bg, onSurface = Color.White, onBackground = Color.White,
            surfaceContainer = Color(0xCC141418), surfaceVariant = Color(0xD9141418),
            onSurfaceVariant = Color(0xFFA1A1AA)
        ),
        content = content
    )
}
