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
    val phase = if (playing) rememberInfiniteTransition(label = "wave").animateFloat(
        0f, 6.283f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "phase"
    ).value else 0f
    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val columns = 31
            val rows = 9
            val dx = size.width / (columns + 1)
            val dy = size.height / (rows + 1)
            repeat(columns) { xIndex ->
                val x = dx * (xIndex + 1)
                val envelope = kotlin.math.sin((xIndex.toFloat() / columns) * Math.PI).toFloat()
                repeat(rows) { yIndex ->
                    val wave = kotlin.math.sin(xIndex * .38f + phase + yIndex * .31f)
                    val center = size.height / 2f + wave * size.height * .18f * envelope
                    val y = dy * (yIndex + 1)
                    val distance = kotlin.math.abs(y - center)
                    val alpha = (1f - distance / (size.height * .42f)).coerceIn(.08f, .8f)
                    drawCircle(color.copy(alpha = alpha), radius = if (playing) 2.4.dp.toPx() else 1.8.dp.toPx(), center = Offset(x, y))
                }
            }
        }
        FilledIconButton(onClick = onStart, modifier = Modifier.size(82.dp).springPress(onStart), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black)) {
            Icon(if (playing) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow, "Запустить волну", modifier = Modifier.size(38.dp))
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
                        FilterChip(mood == query, { vm.mood.value = query }, { Text(label) }, modifier = Modifier.springPress { vm.mood.value = query })
                    }
                }
                Text("Источники", color = Color.White, style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(WaveSource.ALL to "Все источники", WaveSource.SOUNDCLOUD to "Ремиксы / SoundCloud", WaveSource.OFFICIAL to "Официальные треки")) { (value, label) ->
                        FilterChip(source == value, { vm.waveSource.value = value }, { Text(label) }, modifier = Modifier.springPress { vm.waveSource.value = value })
                    }
                }
                Text("Слушайте сегодня", color = Color.White, style = MaterialTheme.typography.titleLarge)
                if (today.isEmpty()) Text("Послушайте или лайкните пару треков, и они появятся здесь", color = Color(0xFFA1A1AA))
            }
        }
        itemsIndexed(today) { i, t -> TrackRow(t, { vm.player.play(today, i) }) }
    }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel) = WaveScreen(vm)
