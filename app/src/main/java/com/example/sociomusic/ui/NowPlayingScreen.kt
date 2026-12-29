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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun NowPlayingScreen(vm: MainViewModel, onBack: () -> Unit, onLyrics: () -> Unit) {
    val state by vm.player.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf(false) }
    val track = state.track ?: return
    val mono = settings.coverFilter == CoverFilter.MONO
    val blurred = settings.coverFilter == CoverFilter.BLUR
    val back: @Composable () -> Unit = {
        IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Свернуть") }
    }

    if (settings.playerStyle == PlayerStyle.FULL) {
        Box(Modifier.fillMaxSize()) {
            Cover(track.artworkUrl, Modifier.fillMaxSize(), mono, blurred)
            val bg = MaterialTheme.colorScheme.background
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 0.8f to bg)))
            back()
            Column(Modifier.align(Alignment.BottomCenter).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Controls(vm, track, onLyrics) { dialog = true }
            }
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.align(Alignment.Start)) { back() }
            if (settings.playerStyle == PlayerStyle.VINYL) Vinyl(track.artworkUrl, state.isPlaying, mono, blurred)
            else Cover(
                track.artworkUrl,
                Modifier.fillMaxWidth().aspectRatio(1f)
                    .shadow(32.dp, RoundedCornerShape(28.dp), spotColor = MaterialTheme.colorScheme.primary)
                    .clip(RoundedCornerShape(28.dp)),
                mono, blurred
            )
            Spacer(Modifier.height(24.dp))
            Controls(vm, track, onLyrics) { dialog = true }
        }
    }
    if (dialog) PlaylistDialog(vm, track) { dialog = false }
}

@Composable
private fun Vinyl(url: String?, playing: Boolean, mono: Boolean, blurred: Boolean) {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) {
            angle.animateTo(angle.value + 360f, tween(12_000, easing = LinearEasing))
        }
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).rotate(angle.value).clip(CircleShape).background(Color(0xFF0C0C0E)),
        contentAlignment = Alignment.Center
    ) {
        for (i in 0..5) {
            Box(Modifier.fillMaxSize(0.97f - i * 0.055f).border(1.dp, Color.White.copy(alpha = 0.09f), CircleShape))
        }
        Cover(url, Modifier.fillMaxSize(0.62f).clip(CircleShape), mono, blurred)
        Box(Modifier.size(14.dp).clip(CircleShape).background(Color.Black))
    }
}

@Composable
private fun Controls(vm: MainViewModel, track: Track, onLyrics: () -> Unit, onAdd: () -> Unit) {
    val state by vm.player.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val liked by vm.liked.collectAsStateWithLifecycle()
    var drag by remember { mutableStateOf<Float?>(null) }
    val accent = MaterialTheme.colorScheme.primary
    val plain = MaterialTheme.colorScheme.onSurface
    val duration = state.durationMs.coerceAtLeast(1)
    val fraction = (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)

    Text(track.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    SeekBar(settings.slider, fraction, track.id, { drag = it }) { vm.player.seekTo((it * duration).toLong()) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(time(drag?.let { (it * duration).toLong() } ?: state.positionMs))
        Text(time(state.durationMs))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconButton(onClick = { vm.player.toggleShuffle() }) {
            Icon(Icons.Filled.Shuffle, "Перемешать", tint = if (state.shuffle) accent else plain)
        }
        IconButton(onClick = { vm.player.previous() }) { Icon(Icons.Filled.SkipPrevious, "Предыдущий", Modifier.size(36.dp)) }
        FilledIconButton(onClick = { vm.player.togglePlay() }, modifier = Modifier.size(72.dp)) {
            if (state.isBuffering) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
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
        IconButton(onClick = onAdd) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист") }
        TextButton(onClick = onLyrics) { Text("Текст песни") }
    }
}

@Composable
fun PlaylistDialog(vm: MainViewModel, track: Track, close: () -> Unit) {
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
