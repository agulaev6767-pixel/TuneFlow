package com.example.sociomusic.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun NowPlayingScreen(vm: MainViewModel, onBack: () -> Unit, onLyrics: () -> Unit) {
    val state by vm.player.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf(false) }
    var celebration by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(celebration) { if (celebration) { kotlinx.coroutines.delay(1800); celebration = false } }
    val track = state.track ?: return
    val coverFilter = settings.coverFilter
    val back: @Composable () -> Unit = {
        IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Свернуть") }
    }

    val coverScale by animateFloatAsState(if (state.isPlaying) 1f else 0.90f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "cover-pause-scale")
    if (settings.playerStyle == PlayerStyle.FULL) {
        CoverGradientBackground(track.artworkUrl, Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                Cover(track.artworkUrl, Modifier.fillMaxSize().graphicsLayer { scaleX = coverScale; scaleY = coverScale }.combinedClickable(onClick = {}, onLongClick = { vm.likeCurrent(); haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); celebration = true }), filter = coverFilter)
                if (celebration) HeartBurst(Modifier.fillMaxSize())
            }
            val bg = MaterialTheme.colorScheme.background
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 0.8f to bg)))
            back()
            Column(Modifier.align(Alignment.BottomCenter).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (settings.cyberCassette) CyberCassette(state.isPlaying)
                Controls(vm, track, onLyrics) { dialog = true }
            }
        }
        }
    } else {
        CoverGradientBackground(track.artworkUrl, Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.align(Alignment.Start)) { back() }
            if (settings.playerStyle == PlayerStyle.VINYL) Box(Modifier.fillMaxWidth().graphicsLayer { scaleX = coverScale; scaleY = coverScale }) { Vinyl(track.artworkUrl, state.isPlaying, coverFilter) }
            else Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                Cover(track.artworkUrl, Modifier.fillMaxSize()
                    .shadow(32.dp, RoundedCornerShape(28.dp), spotColor = MaterialTheme.colorScheme.primary)
                    .clip(RoundedCornerShape(28.dp)).graphicsLayer { scaleX = coverScale; scaleY = coverScale }
                    .combinedClickable(onClick = {}, onLongClick = { vm.likeCurrent(); haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); celebration = true }), filter = coverFilter)
                if (celebration) HeartBurst(Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(24.dp))
            if (settings.cyberCassette) CyberCassette(state.isPlaying)
            Controls(vm, track, onLyrics) { dialog = true }
        }
        }
    }
    if (dialog) PlaylistDialog(vm, track) { dialog = false }
}

@Composable
private fun Vinyl(url: String?, playing: Boolean, filter: CoverFilter) {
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
        Cover(url, Modifier.fillMaxSize(0.62f).clip(CircleShape), filter = filter)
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
    val titleAlignment = if (settings.centeredTitle) TextAlign.Center else TextAlign.Start
    val likeScale = remember { Animatable(1f) }
    LaunchedEffect(liked) {
        if (liked) {
            likeScale.animateTo(1.28f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
            likeScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        } else likeScale.snapTo(1f)
    }
    val plain = MaterialTheme.colorScheme.onSurface
    val duration = state.durationMs.coerceAtLeast(1)
    val fraction = (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)

    Text(track.title, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = titleAlignment, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    SeekBar(settings.slider, fraction, track.id, { drag = it }) { vm.player.seekTo((it * duration).toLong()) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(time(drag?.let { (it * duration).toLong() } ?: state.positionMs))
        Text(time(state.durationMs))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconButton(onClick = { vm.player.toggleShuffle() }, modifier = Modifier.springPress { vm.player.toggleShuffle() }) {
            Icon(Icons.Filled.Shuffle, "Перемешать", tint = if (state.shuffle) accent else plain)
        }
        IconButton(onClick = { vm.player.previous() }, modifier = Modifier.springPress { vm.player.previous() }) { Icon(Icons.Filled.SkipPrevious, "Предыдущий", Modifier.size(36.dp)) }
        FilledIconButton(onClick = { vm.player.togglePlay() }, modifier = Modifier.size(72.dp).springPress { vm.player.togglePlay() }) {
            if (state.isBuffering) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
            else Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Играть или пауза", Modifier.size(40.dp))
        }
        IconButton(onClick = { vm.player.next() }, modifier = Modifier.springPress { vm.player.next() }) { Icon(Icons.Filled.SkipNext, "Следующий", Modifier.size(36.dp)) }
        IconButton(onClick = { vm.player.cycleRepeat() }, modifier = Modifier.springPress { vm.player.cycleRepeat() }) {
            Icon(
                if (state.repeatMode == 1) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                "Повтор", tint = if (state.repeatMode != 0) accent else plain
            )
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
        IconButton(onClick = { vm.toggleLike() }, modifier = Modifier.springPress { vm.toggleLike() }) {
            Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Нравится", modifier = Modifier.graphicsLayer { scaleX = likeScale.value; scaleY = likeScale.value }, tint = if (liked) accent else plain)
        }
        IconButton(onClick = onAdd, modifier = Modifier.springPress(onAdd)) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист") }
        TextButton(onClick = onLyrics, modifier = Modifier.springPress(onLyrics)) { Text("Текст песни") }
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

@Composable
private fun HeartBurst(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val symbols = listOf("♥", "♫", "♪", "♥", "✦", "♫", "♥")
        symbols.forEachIndexed { index, symbol ->
            val x = listOf(-.36f, -.22f, -.08f, .08f, .22f, .36f, 0f)[index]
            val y = listOf(-.35f, -.48f, -.28f, -.44f, -.30f, -.48f, -.56f)[index]
            Text(symbol, color = if (index % 2 == 0) Color(0xFFFF5C9A) else Color(0xFF66F4E0), style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.offset(150.dp * x, 150.dp * y))
        }
    }
}

@Composable
private fun CyberCassette(playing: Boolean) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) rotation.animateTo(rotation.value + 360f, tween(2200, easing = LinearEasing))
    }
    Row(Modifier.padding(bottom = 14.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xDD151A2C)).border(1.dp, Color(0xFF55F3E2), RoundedCornerShape(14.dp)).padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        repeat(2) {
            Box(Modifier.size(34.dp).rotate(rotation.value).border(3.dp, Color(0xFFFF5C9A), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(9.dp).background(Color(0xFF55F3E2), CircleShape))
            }
        }
        Text("CYBER CASSETTE", color = Color(0xFF55F3E2), style = MaterialTheme.typography.labelSmall)
    }
}
