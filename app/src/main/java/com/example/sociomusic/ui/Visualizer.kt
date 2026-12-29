package com.example.sociomusic.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.draw.drawBehind
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.sociomusic.playback.PlaybackAudioEffects
import kotlin.math.*

const val BARS = 48

/** Спектр 0..1. Без разрешения или при ошибке Visualizer — симуляция ритма. */
@Composable
fun rememberSpectrum(playing: Boolean): State<FloatArray> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(playing) {
        val prefs = context.getSharedPreferences("visualizer", 0)
        if (playing && !allowed() && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            ask.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val out = remember { mutableStateOf(FloatArray(BARS)) }
    LaunchedEffect(playing, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var v: Visualizer? = null
            var fft = ByteArray(0)
            var tick = 0
            try {
                while (true) {
                    if (v == null && playing && allowed() && tick % 30 == 0) v = runCatching {
                        Visualizer(PlaybackAudioEffects.sessionId()).apply {
                            if (!enabled) captureSize = Visualizer.getCaptureSizeRange()[1]
                            enabled = true
                        }
                    }.getOrNull()
                    val real = playing && v != null && runCatching {
                        val size = v!!.captureSize
                        if (fft.size != size) fft = ByteArray(size)
                        v!!.getFft(fft) == Visualizer.SUCCESS
                    }.getOrDefault(false)
                    val t = tick * .033f
                    val beat = (1f - (t * 2f) % 1f).pow(3)
                    val old = out.value
                    out.value = FloatArray(BARS) { i ->
                        val target = when {
                            !playing -> 0f
                            real -> { val k = 2 + i * 2; if (k + 1 < fft.size) (hypot(fft[k].toFloat(), fft[k + 1].toFloat()) / 90f).coerceAtMost(1f) else 0f }
                            else -> (beat * (1f - i / BARS.toFloat() * .6f) + .2f * abs(sin(t * 5 + i * .7f))).coerceAtMost(1f)
                        }
                        max(target, old[i] * .82f)
                    }
                    tick++
                    kotlinx.coroutines.delay(33)
                }
            } finally {
                runCatching { v?.release() }
            }
        }
    }
    return out
}

fun FloatArray.bass() = (0 until 6).sumOf { this[it].toDouble() }.toFloat() / 6f

/** Столбики вокруг обложки: по кругу (пластинка) или вдоль краёв квадрата. */
fun Modifier.beatHalo(spectrum: State<FloatArray>, color: Color, round: Boolean) = drawBehind {
    val s = spectrum.value
    val max = 20.dp.toPx()
    val c = center
    for (i in 0 until BARS) {
        val len = 2.dp.toPx() + s[if (i < BARS / 2) i else BARS - 1 - i] * max
        val from: Offset
        val dir: Offset
        if (round) {
            val a = i * 2 * PI.toFloat() / BARS
            dir = Offset(cos(a), sin(a))
            from = c + dir * (size.minDimension / 2)
        } else {
            val side = i / 12
            val p = (i % 12 + .5f) / 12
            dir = listOf(Offset(0f, -1f), Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f))[side]
            from = listOf(Offset(p * size.width, 0f), Offset(size.width, p * size.height), Offset((1 - p) * size.width, size.height), Offset(0f, (1 - p) * size.height))[side]
        }
        drawLine(color.copy(alpha = .85f), from, from + dir * len, 4.dp.toPx(), StrokeCap.Round)
    }
}
