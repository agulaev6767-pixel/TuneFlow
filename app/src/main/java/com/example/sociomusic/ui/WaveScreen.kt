package com.example.sociomusic.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.*

private val moods = listOf(
    "Ночной город" to "night drive synthwave", "Для фокуса" to "lofi focus beats",
    "В ритме" to "upbeat dance hits", "Медленнее" to "slowed reverb"
)

@Composable
fun SoundWave(playing: Boolean, onStart: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val spectrum = rememberSpectrum(playing)
    val transition = rememberInfiniteTransition(label = "living-wave")
    val phase by transition.animateFloat(0f, (Math.PI * 2).toFloat(), infiniteRepeatable(
        animation = tween(if (playing) 1700 else 9000, easing = LinearEasing), repeatMode = RepeatMode.Restart
    ), label = "wave-phase")
    val pulse by transition.animateFloat(.94f, if (playing) 1.16f else 1.02f, infiniteRepeatable(
        animation = tween(if (playing) 850 else 4200, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse
    ), label = "wave-pulse")
    Box(Modifier.fillMaxWidth().height(238.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = spectrum.value
            val amplitude = size.height * if (playing) .14f + s.bass() * .16f else .10f
            for (i in 0 until BARS) {
                val a = i * 2 * Math.PI.toFloat() / BARS
                val dir = Offset(kotlin.math.cos(a), kotlin.math.sin(a))
                val r = 60.dp.toPx()
                drawLine(color, center + dir * r, center + dir * (r + 3.dp.toPx() + s[if (i < BARS / 2) i else BARS - 1 - i] * 44.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            }
            val centerY = size.height * .50f
            repeat(5) { layer ->
                val path = androidx.compose.ui.graphics.Path()
                val points = 90
                for (i in 0..points) {
                    val x = size.width * i / points
                    val normalized = i.toFloat() / points
                    val envelope = kotlin.math.sin(normalized * Math.PI).toFloat().coerceAtLeast(0f)
                    val wave = kotlin.math.sin(normalized * 13.5 + phase * (1f + layer * .075f) + layer * 1.17).toFloat()
                    val secondary = kotlin.math.sin(normalized * 25.0 - phase * .52 + layer).toFloat() * .24f
                    val y = centerY + (wave + secondary) * amplitude * envelope * (1f - layer * .105f) + (layer - 2) * 7.dp.toPx()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                val tint = when (layer % 3) { 0 -> color; 1 -> Color(0xFF67E9E0); else -> Color(0xFFB36BFF) }
                drawPath(path, tint.copy(alpha = .10f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 18.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawPath(path, tint.copy(alpha = if (playing) .70f else .38f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = (3.5f - layer * .35f).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
        Box(Modifier.size(112.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }.background(color.copy(alpha = if (playing) .12f else .055f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            BFilledIconButton(onClick = onStart, modifier = Modifier.size(82.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black)) {
                Icon(if (playing) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow, "Запустить волну", modifier = Modifier.size(38.dp))
            }
        }
    }
}

@Composable
fun WaveScreen(vm: MainViewModel) {
    val player by vm.player.state.collectAsStateWithLifecycle()
    val mood by vm.mood.collectAsStateWithLifecycle()
    val source by vm.waveSource.collectAsStateWithLifecycle()
    val status by vm.waveStatus.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val today = remember(favorites, recent) { (favorites + recent).distinctBy { it.id }.shuffled().take(8) }

    CoverGradientBackground(player.track?.artworkUrl, Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp)) {
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Моя волна", color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
                SoundWave(player.isPlaying) { vm.startWave() }
                Text("Запустить волну", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
                if (status.isNotEmpty()) Text(status, color = Color(0xFFA1A1AA))
                Text("Настроение", color = Color.White, style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(moods) { (label, query) ->
                        BFilterChip(mood == query, { vm.mood.value = query }, { Text(label) })
                    }
                }
                Text("Источники", color = Color.White, style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(WaveSource.ALL to "Все источники", WaveSource.SOUNDCLOUD to "Ремиксы / SoundCloud", WaveSource.OFFICIAL to "Официальные треки")) { (value, label) ->
                        BFilterChip(source == value, { vm.waveSource.value = value }, { Text(label) })
                    }
                }
                Text("Слушайте сегодня", color = Color.White, style = MaterialTheme.typography.titleLarge)
                if (today.isEmpty()) Text("Послушайте или лайкните пару треков, и они появятся здесь", color = Color(0xFFA1A1AA))
            }
        }
        itemsIndexed(today) { i, t -> TrackRow(t, { vm.player.play(today, i) }) { DownloadTrackButton(vm, t) } }
    }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel) = WaveScreen(vm)
