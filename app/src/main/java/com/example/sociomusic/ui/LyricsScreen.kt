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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.*
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight

@Composable
fun LyricsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val player by vm.player.state.collectAsStateWithLifecycle()
    val state by vm.lyrics.collectAsStateWithLifecycle()
    var manual by remember { mutableStateOf(false) }
    val track = player.track
    val lines = state.lyrics?.synced.orEmpty()
    val active = lines.indexOfLast { it.timeMs <= player.positionMs }
    val list = rememberLazyListState()

    LaunchedEffect(active, lines) {
        if (active >= 0) list.animateScrollToItem(active, -list.layoutInfo.viewportSize.height / 3)
    }

    Box(Modifier.fillMaxSize()) {
        Cover(track?.artworkUrl, Modifier.fillMaxSize(), blurred = true)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Закрыть текст") }
                    if (!state.loading && track != null) TextButton(onClick = { manual = true }) { Text("Найти текст вручную") }
                }
                val message = when {
                    state.loading -> "Ищем текст…"
                    state.error != null -> "Не удалось загрузить текст: ${state.error}"
                    state.lyrics?.instrumental == true -> "Инструментальный трек"
                    lines.isEmpty() -> state.lyrics?.plain ?: "Текст не найден. Нажмите «Найти текст вручную»."
                    else -> null
                }
                if (message != null) {
                    Text(
                        message,
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                        style = MaterialTheme.typography.headlineSmall
                    )
                } else {
                    LazyColumn(state = list, contentPadding = PaddingValues(24.dp)) {
                        itemsIndexed(lines) { i, line ->
                            val color by animateColorAsState(
                                if (i == active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f),
                                label = "line"
                            )
                            val scale by animateFloatAsState(if (i == active) 1f else 0.9f, label = "scale")
                            Text(
                                line.text.ifEmpty { "♪" },
                                Modifier.fillMaxWidth()
                                    .clickable { vm.player.seekTo(line.timeMs) }
                                    .padding(vertical = 12.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    },
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
    if (manual && track != null) ManualSearch(vm, track) { manual = false }
}

@Composable
private fun ManualSearch(vm: MainViewModel, track: Track, close: () -> Unit) {
    val guess = remember(track.id) { com.example.sociomusic.data.remote.QuerySanitizer.parse(track) }
    var query by remember { mutableStateOf("${guess.artist} ${guess.title}") }
    val results by vm.candidates.collectAsStateWithLifecycle()
    val status by vm.manualStatus.collectAsStateWithLifecycle()
    LaunchedEffect(track.id) { vm.searchLyrics(query) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Поиск текста") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true)
                if (status.isNotEmpty()) Text(status)
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(results) { c ->
                        val kind = if (c.synced) "с таймингами" else "без таймингов"
                        TextButton(onClick = { vm.chooseLyrics(track.id, c.json); close() }) {
                            Text("${c.artist}: ${c.title} (${time(c.durationSec * 1000)}, $kind)")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.searchLyrics(query) }) { Text("Искать") } },
        dismissButton = { TextButton(onClick = close) { Text("Закрыть") } }
    )
}
