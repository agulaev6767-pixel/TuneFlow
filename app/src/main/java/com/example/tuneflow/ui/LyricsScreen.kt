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
fun LyricsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val player by vm.player.state.collectAsStateWithLifecycle()
    val state by vm.lyrics.collectAsStateWithLifecycle()
    val lines = state.lyrics?.synced.orEmpty()
    val active = lines.indexOfLast { it.timeMs <= player.positionMs }
    val list = rememberLazyListState()

    LaunchedEffect(active, lines) {
        if (active >= 0) list.animateScrollToItem(active, -list.layoutInfo.viewportSize.height / 3)
    }

    Column(Modifier.fillMaxSize()) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.KeyboardArrowDown, "Закрыть текст") }
        val message = when {
            state.loading -> "Ищем текст…"
            state.error != null -> "Не удалось загрузить текст: ${state.error}"
            state.lyrics?.instrumental == true -> "Инструментальный трек"
            lines.isEmpty() -> state.lyrics?.plain ?: "Текст не найден"
            else -> null
        }
        if (message != null) {
            Text(message, Modifier.verticalScroll(rememberScrollState()).padding(24.dp))
        } else {
            LazyColumn(state = list, contentPadding = PaddingValues(24.dp)) {
                itemsIndexed(lines) { i, line ->
                    Text(
                        line.text.ifEmpty { "♪" },
                        Modifier.fillMaxWidth().clickable { vm.player.seekTo(line.timeMs) }.padding(vertical = 10.dp),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (i == active) MaterialTheme.colorScheme.primary else Color.Gray
                    )
                }
            }
        }
    }
}
