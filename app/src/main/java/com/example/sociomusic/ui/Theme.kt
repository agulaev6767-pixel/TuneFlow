package com.example.sociomusic.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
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

/** Насыщенный цвет обложки, осветлённый для читаемости на тёмном фоне. */
@Composable
fun rememberCoverColor(url: String?): Color? {
    val context = LocalContext.current
    val color by produceState<Color?>(null, url) {
        value = null
        if (url == null) return@produceState
        val request = ImageRequest.Builder(context).data(url).size(32).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return@produceState
        val bitmap = result.image.toBitmap()
        val hsv = FloatArray(3)
        var best: FloatArray? = null
        var score = 0.15f
        for (x in 0 until bitmap.width) for (y in 0 until bitmap.height) {
            android.graphics.Color.colorToHSV(bitmap.getPixel(x, y), hsv)
            if (hsv[1] * hsv[2] > score) {
                score = hsv[1] * hsv[2]
                best = hsv.copyOf()
            }
        }
        value = best?.let { Color.hsv(it[0], it[1].coerceAtMost(0.7f), 1f) }
    }
    return color
}

@Composable
fun SocioTheme(accent: Color, amoled: Boolean, content: @Composable () -> Unit) {
    val bg = if (amoled) Color.Black else Color(0xFF111016)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            onPrimary = if (accent.luminance() > 0.3f) Color.Black else Color.White,
            secondaryContainer = accent.copy(alpha = 0.22f), onSecondaryContainer = accent,
            background = bg, surface = bg,
            surfaceContainer = Color(0xCC1B1A22), surfaceVariant = Color(0xD924222D),
            onSurfaceVariant = Color(0xFFB9B6C6)
        ),
        content = content
    )
}
