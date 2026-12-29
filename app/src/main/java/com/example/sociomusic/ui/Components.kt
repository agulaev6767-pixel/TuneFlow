package com.example.sociomusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.sociomusic.data.*

fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

/** Загружает чёткую обложку в высоком разрешении; fallback maxresdefault → hqdefault. */
@Composable
fun Cover(url: String?, modifier: Modifier, mono: Boolean = false, filter: CoverFilter = CoverFilter.NONE) {
    val context = LocalContext.current
    // Обложка всегда загружается в высоком разрешении; размытие применяется
    // только к фону виджета, но не к самой картинке трека.
    var imageUrl by remember(url) { mutableStateOf(url) }
    val model = remember(imageUrl) {
        ImageRequest.Builder(context).data(imageUrl).size(1200).build()
    }
    AsyncImage(
        model = model, contentDescription = null, contentScale = ContentScale.Crop,
        onError = {
            if (imageUrl?.contains("maxresdefault") == true) imageUrl = imageUrl?.replace("maxresdefault", "hqdefault")
        },
        colorFilter = when {
            mono || filter == CoverFilter.MONO -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            filter == CoverFilter.SEPIA -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )))
            filter == CoverFilter.SATURATE -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.55f) })
            else -> null
        },
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

@Composable
fun TrackRow(track: Track, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.bounce().clickable(onClick = onClick),
        leadingContent = { Cover(track.artworkUrl, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))) },
        headlineContent = { Text(track.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
    val settings by vm.settings.collectAsStateWithLifecycle()
    val track = state.track ?: return
    val accent = MaterialTheme.colorScheme.primary
    val likeScale = remember { Animatable(1f) }
    LaunchedEffect(liked) {
        if (liked) {
            likeScale.animateTo(1.24f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
            likeScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        } else likeScale.snapTo(1f)
    }
    Box(
        Modifier
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF141418))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .bounce().clickable(onClick = onOpen)
    ) {
        Cover(track.artworkUrl, Modifier.matchParentSize().blur((settings.glassBlur * 24f).dp))
        Box(Modifier.matchParentSize().background(Color(0xFF0A0A0D).copy(alpha = 0.72f)))
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(track.artworkUrl, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(track.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.error ?: track.artist, color = Color(0xFFB4B4BE), maxLines = 1, style = MaterialTheme.typography.bodySmall)
                }
                BIconButton(onClick = { vm.toggleLike() }) {
                    Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Нравится", modifier = Modifier.graphicsLayer { scaleX = likeScale.value; scaleY = likeScale.value }, tint = if (liked) accent else Color.White)
                }
                BIconButton(onClick = { vm.player.togglePlay() }) {
                    Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Играть или пауза", tint = Color.White)
                }
                BIconButton(onClick = { vm.player.next() }) {
                    Icon(Icons.Filled.SkipNext, "Следующий", tint = Color.White)
                }
            }
            val progress = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(2.dp).background(accent))
        }
    }
}

@Composable
fun DownloadTrackButton(vm: MainViewModel, track: Track) {
    val progress by vm.downloadProgress.collectAsStateWithLifecycle()
    val downloaded by vm.downloaded.collectAsStateWithLifecycle()
    val done = downloaded.any { it.id == track.id }
    val active = progress[track.id]
    BIconButton(onClick = { if (!done && active == null) vm.downloadTrack(track) }) {
        if (active != null && active < 1f) CircularProgressIndicator(progress = { active }, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        else Icon(if (done) Icons.Filled.OfflinePin else Icons.Filled.Download, if (done) "Скачано" else "Скачать", tint = if (done) MaterialTheme.colorScheme.primary else Color.White)
    }
}
