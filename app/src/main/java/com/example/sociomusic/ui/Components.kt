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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision

fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

/** Размытие через крошечную копию картинки: работает на любой версии Android. */
@Composable
fun Cover(url: String?, modifier: Modifier, mono: Boolean = false, blurred: Boolean = false) {
    val context = LocalContext.current
    val model = remember(url, blurred) {
        ImageRequest.Builder(context).data(url)
            .apply { if (blurred) size(32).precision(Precision.EXACT) }
            .build()
    }
    AsyncImage(
        model = model, contentDescription = null, contentScale = ContentScale.Crop,
        colorFilter = if (mono) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

@Composable
fun TrackRow(track: Track, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { Cover(track.artworkUrl, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))) },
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
    val liked by vm.liked.collectAsStateWithLifecycle()
    val track = state.track ?: return
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier.padding(horizontal = 10.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(track.artworkUrl, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.error ?: track.artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { vm.toggleLike() }) {
                Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Нравится", tint = accent)
            }
            IconButton(onClick = { vm.player.togglePlay() }) {
                Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Играть или пауза")
            }
            IconButton(onClick = { vm.player.next() }) { Icon(Icons.Filled.SkipNext, "Следующий") }
        }
        val progress = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(2.dp).background(accent))
    }
}
