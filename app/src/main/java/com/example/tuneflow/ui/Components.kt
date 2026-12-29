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

fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun Cover(url: String?, modifier: Modifier) = AsyncImage(
    model = url, contentDescription = null, contentScale = ContentScale.Crop,
    modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
)

@Composable
fun TrackRow(track: Track, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { Cover(track.artworkUrl, Modifier.size(52.dp)) },
        headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val length = if (track.durationSec > 0) ", " + time(track.durationSec * 1000) else ""
            Text("${track.artist}$length, ${track.source}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = trailing
    )
}

@Composable
fun MiniPlayer(vm: MainViewModel, onOpen: () -> Unit) {
    val state by vm.player.state.collectAsStateWithLifecycle()
    val track = state.track ?: return
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onOpen)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(track.artworkUrl, Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.error ?: track.artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = vm.player::togglePlay) {
                Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Играть или пауза")
            }
            IconButton(onClick = { vm.player.next() }) { Icon(Icons.Filled.SkipNext, "Следующий") }
        }
        val progress = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(2.dp))
    }
}
