package com.example.tuneflow.ui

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.tuneflow.data.Track

@Composable
fun NowPlayingScreen(vm: MainViewModel, onBack: () -> Unit, onLyrics: () -> Unit) {
    val state by vm.player.state.collectAsStateWithLifecycle()
    val liked by vm.liked.collectAsStateWithLifecycle()
    var drag by remember { mutableStateOf<Float?>(null) }
    var dialog by remember { mutableStateOf(false) }
    val track = state.track ?: return
    val accent = MaterialTheme.colorScheme.primary
    val plain = MaterialTheme.colorScheme.onSurface

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) {
            Icon(Icons.Filled.KeyboardArrowDown, "Свернуть")
        }
        Cover(track.artworkUrl, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(24.dp))
        Text(track.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 2)
        Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val duration = state.durationMs.coerceAtLeast(1).toFloat()
        val position = drag ?: state.positionMs.toFloat().coerceAtMost(duration)
        Slider(
            value = position, valueRange = 0f..duration,
            onValueChange = { drag = it },
            onValueChangeFinished = { drag?.let { vm.player.seekTo(it.toLong()) }; drag = null }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(time(position.toLong()))
            Text(time(state.durationMs))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconButton(onClick = { vm.player.toggleShuffle() }) {
                Icon(Icons.Filled.Shuffle, "Перемешать", tint = if (state.shuffle) accent else plain)
            }
            IconButton(onClick = { vm.player.previous() }) { Icon(Icons.Filled.SkipPrevious, "Предыдущий", Modifier.size(36.dp)) }
            FilledIconButton(onClick = { vm.player.togglePlay() }, modifier = Modifier.size(72.dp)) {
                if (state.isBuffering) CircularProgressIndicator(color = Color.Black)
                else Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Играть или пауза", Modifier.size(40.dp))
            }
            IconButton(onClick = { vm.player.next() }) { Icon(Icons.Filled.SkipNext, "Следующий", Modifier.size(36.dp)) }
            IconButton(onClick = { vm.player.cycleRepeat() }) {
                Icon(
                    if (state.repeatMode == 1) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Повтор", tint = if (state.repeatMode != 0) accent else plain
                )
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            IconButton(onClick = { vm.toggleLike() }) {
                Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Нравится", tint = if (liked) accent else plain)
            }
            IconButton(onClick = { dialog = true }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист") }
            TextButton(onClick = onLyrics) { Text("Текст песни") }
        }
    }
    if (dialog) PlaylistDialog(vm, track) { dialog = false }
}

@Composable
private fun PlaylistDialog(vm: MainViewModel, track: Track, close: () -> Unit) {
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Добавить в плейлист") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                playlists.forEach { p ->
                    TextButton(onClick = { vm.addToPlaylist(p.id, track); close() }) { Text(p.name) }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Новый плейлист") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { vm.createPlaylist(name.trim(), track); close() }) {
                Text("Создать")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
}
