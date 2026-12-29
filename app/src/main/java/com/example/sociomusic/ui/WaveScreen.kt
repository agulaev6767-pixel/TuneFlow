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
fun SoundWave(playing: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    val phase = if (playing) rememberInfiniteTransition(label = "wave").animateFloat(
        0f, 6.283f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "phase"
    ).value else 0f
    Canvas(Modifier.fillMaxWidth().height(72.dp)) {
        val step = size.width / 32
        repeat(32) { i ->
            val h = size.height * (0.15f + 0.8f * kotlin.math.abs(kotlin.math.sin(i * 0.45f + phase)))
            val x = step * (i + 0.5f)
            drawLine(color, Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), step * 0.4f, StrokeCap.Round)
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
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Моя волна", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
                SoundWave(player.isPlaying)
                Button(onClick = { vm.startWave() }, modifier = Modifier.fillMaxWidth().height(64.dp).springPress { vm.startWave() }) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text("Запустить волну", style = MaterialTheme.typography.titleMedium)
                }
                if (status.isNotEmpty()) Text(status)
                Text("Настроение", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(moods) { (label, query) ->
                        FilterChip(mood == query, { vm.mood.value = query }, { Text(label) }, modifier = Modifier.springPress { vm.mood.value = query })
                    }
                }
                Text("Источники", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(WaveSource.ALL to "Все источники", WaveSource.SOUNDCLOUD to "Ремиксы / SoundCloud", WaveSource.OFFICIAL to "Официальные треки")) { (value, label) ->
                        FilterChip(source == value, { vm.waveSource.value = value }, { Text(label) }, modifier = Modifier.springPress { vm.waveSource.value = value })
                    }
                }
                Text("Слушайте сегодня", style = MaterialTheme.typography.titleLarge)
                if (today.isEmpty()) Text("Послушайте или лайкните пару треков, и они появятся здесь")
            }
        }
        itemsIndexed(today) { i, t -> TrackRow(t, { vm.player.play(today, i) }) }
    }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel) = WaveScreen(vm)
