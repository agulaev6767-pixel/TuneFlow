package com.example.sociomusic.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var translate by remember { mutableStateOf(false) }
    val translations = remember { mutableStateMapOf<String, String>() }
    val track = player.track
    var share by remember(track?.id) { mutableStateOf(false) }
    var picked by remember(track?.id) { mutableStateOf(listOf<Pair<Int, String>>()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    fun pick(i: Int, text: String) {
        picked = if (picked.any { it.first == i }) picked.filter { it.first != i }
        else if (picked.size < 4 && text.isNotBlank()) picked + (i to text) else picked
    }
    fun frame(i: Int) = if (picked.any { it.first == i }) Modifier.border(2.dp, Color.White, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(horizontal = 8.dp) else Modifier
    val lines = state.lyrics?.synced.orEmpty()
    val active = lines.indexOfLast { it.timeMs <= player.positionMs }
    val list = rememberLazyListState()

    LaunchedEffect(active, lines) {
        if (active >= 0 && !share) list.animateScrollToItem(active, -list.layoutInfo.viewportSize.height / 3)
    }

    Box(Modifier.fillMaxSize()) {
        Cover(track?.artworkUrl, Modifier.fillMaxSize().blur(24.dp))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    BIconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Закрыть текст") }
                    if (!state.loading && track != null) Row(Modifier.horizontalScroll(rememberScrollState())) { BTextButton(onClick = { share = !share; picked = emptyList() }) { Text(if (share) "Отмена" else "Поделиться") }; BTextButton(onClick = { translate = !translate }) { Text(if (translate) "Скрыть перевод" else "Перевести") }; BTextButton(onClick = { manual = true }) { Text("Найти текст вручную") } }
                }
                val message = when {
                    state.loading -> "Ищем текст…"
                    state.error != null -> "Не удалось загрузить текст: ${state.error}"
                    state.lyrics?.instrumental == true -> "Инструментальный трек"
                    lines.isEmpty() -> state.lyrics?.plain ?: "Текст не найден. Нажмите «Найти текст вручную»."
                    else -> null
                }
                if (message != null) {
                    val plain = state.lyrics?.plain
                    if (!state.loading && !state.lyrics?.instrumental.orFalse() && !plain.isNullOrBlank() && lines.isEmpty()) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            plain.lines().filter { it.isNotBlank() }.forEachIndexed { n, lyricLine ->
                                Column(frame(n).fillMaxWidth().bounce().clickable(enabled = share) { pick(n, lyricLine) }) {
                                    Text(lyricLine, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.titleLarge, lineHeight = MaterialTheme.typography.titleLarge.lineHeight)
                                    if (translate) {
                                        val translated = translations[lyricLine]
                                        LaunchedEffect(lyricLine, translate) { if (translated == null) runCatching { vm.translateLine(lyricLine) }.onSuccess { translations[lyricLine] = it } }
                                        if (translated != null) Text(translated, color = Color.White.copy(alpha = .58f), style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                    } else Text(message, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                } else {
                    LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(24.dp)) {
                        itemsIndexed(lines) { i, line ->
                            val color by animateColorAsState(
                                if (i == active) Color.White else Color.White.copy(alpha = 0.48f),
                                label = "line"
                            )
                            val scale by animateFloatAsState(if (i == active) 1.03f else 0.96f, label = "scale")
                            Column(Modifier.fillMaxWidth().bounce().clickable { if (share) pick(i, line.text) else vm.player.seekTo(line.timeMs) }.then(frame(i)).padding(vertical = 10.dp)) {
                            Text(
                                line.text.ifEmpty { "♪" },
                                Modifier.fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    },
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (i == active) 28.sp else 23.sp),
                                fontWeight = if (i == active) FontWeight.Bold else FontWeight.SemiBold,
                                color = color
                            )
                            if (translate) {
                                val translated = translations[line.text]
                                LaunchedEffect(line.text, translate) { if (translated == null) runCatching { vm.translateLine(line.text) }.onSuccess { translations[line.text] = it } }
                                if (translated != null) Text(translated, color = Color.White.copy(alpha = .58f), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 2.dp))
                            }
                            }
                        }
                    }
                }
                if (share && track != null) Button(
                    onClick = { scope.launch { runCatching { shareQuote(context, track, picked.sortedBy { it.first }.map { it.second }) }.onFailure { android.widget.Toast.makeText(context, "Не удалось создать карточку", android.widget.Toast.LENGTH_SHORT).show() } } },
                    enabled = picked.isNotEmpty(), modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).bounce()
                ) { Text(if (picked.isEmpty()) "Выберите 1–4 строчки" else "Создать карточку") }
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
    BAlertDialog(
        onDismissRequest = close,
        title = { Text("Поиск текста") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true)
                if (status.isNotEmpty()) Text(status)
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(results) { c ->
                        val kind = if (c.synced) "с таймингами" else "без таймингов"
                        BTextButton(onClick = { vm.chooseLyrics(track.id, c.json); close() }) {
                            Text("${c.artist}: ${c.title} (${time(c.durationSec * 1000)}, $kind)")
                        }
                    }
                }
            }
        },
        confirmButton = { BTextButton(onClick = { vm.searchLyrics(query) }) { Text("Искать") } },
        dismissButton = { BTextButton(onClick = close) { Text("Закрыть") } }
    )
}

private fun Boolean?.orFalse() = this ?: false
