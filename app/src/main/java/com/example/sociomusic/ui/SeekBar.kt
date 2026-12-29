package com.example.sociomusic.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress

@Composable
fun SeekBar(style: SliderStyle, fraction: Float, seed: String, onPreview: (Float?) -> Unit, onSeek: (Float) -> Unit) {
    var pressed by remember { mutableStateOf<Float?>(null) }
    val preview by rememberUpdatedState(onPreview)
    val seek by rememberUpdatedState(onSeek)
    val shown = pressed ?: fraction
    val accent = MaterialTheme.colorScheme.primary
    val rest = Color.White.copy(alpha = 0.25f)
    val thickness by animateDpAsState(
        when {
            style != SliderStyle.IOS -> 3.dp
            pressed != null -> 18.dp
            else -> 7.dp
        }, label = "bar"
    )
    // рисунок волны условный: строится из ID трека, а не из самого звука
    val bars = remember(seed) {
        val random = kotlin.random.Random(seed.hashCode())
        List(56) { 0.2f + random.nextFloat() * 0.8f }
    }
    Canvas(
        Modifier.fillMaxWidth().height(48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { seek(it); true }
            }
            .pointerInput(seed) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var value = 0f
                    fun move(x: Float) {
                        value = (x / size.width).coerceIn(0f, 1f)
                        pressed = value
                        preview(value)
                    }
                    move(down.position.x)
                    down.consume()
                    val completed = horizontalDrag(down.id) { move(it.position.x); it.consume() }
                    if (completed) seek(value)
                    pressed = null
                    preview(null)
                }
            }
    ) {
        if (style == SliderStyle.WAVE) {
            val step = size.width / bars.size
            bars.forEachIndexed { i, h ->
                drawRoundRect(
                    if ((i + 0.5f) / bars.size <= shown) accent else rest,
                    Offset(i * step, size.height * (1 - h) / 2),
                    Size(step * 0.6f, size.height * h), CornerRadius(step)
                )
            }
        } else {
            val h = thickness.toPx()
            val top = Offset(0f, (size.height - h) / 2)
            drawRoundRect(rest, top, Size(size.width, h), CornerRadius(h))
            drawRoundRect(accent, top, Size(size.width * shown, h), CornerRadius(h))
            if (style == SliderStyle.THIN) drawCircle(accent, 6.dp.toPx(), Offset(size.width * shown, center.y))
        }
    }
}
