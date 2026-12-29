package com.example.sociomusic.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.sociomusic.data.*
import com.example.sociomusic.data.local.PlaylistEntity

@Composable
fun LibraryScreen(vm: MainViewModel, onOpenPlaylist: (Long) -> Unit = {}) {
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val downloaded by vm.downloaded.collectAsStateWithLifecycle()
    val repeatMix by vm.repeatMix.collectAsStateWithLifecycle()
    val nightMix by vm.nightMix.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshSmartMixes() }
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val artworkRows by vm.playlistArtworks.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf<Track?>(null) }
    var importing by remember { mutableStateOf(false) }
    val tracks = when (tab) { 0 -> favorites; 1 -> recent; 3 -> downloaded; else -> emptyList() }
    val artworkMap = remember(artworkRows) { artworkRows.groupBy { it.playlistId }.mapValues { it.value.mapNotNull { row -> row.artworkUrl }.distinct().take(4) } }

    Column(Modifier.fillMaxSize().background(Color(0xFF08080A))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Медиатека", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
            BTextButton(onClick = { importing = true }) { Icon(Icons.Filled.AddLink, null); Spacer(Modifier.width(6.dp)); Text("Перенести плейлист", color = Color.White) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Мои треки", "История", "Плейлисты", "Скачанное").forEachIndexed { i, title ->
                val selected = tab == i
                BTextButton(onClick = { tab = i }, modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color.White else Color(0xFF17171C))) {
                    Text(title, color = if (selected) Color(0xFF08080A) else Color(0xFFB7B7C0), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
        if (tab == 2) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(name, { name = it }, Modifier.weight(1f), label = { Text("Название плейлиста") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                BIconButton(enabled = name.isNotBlank(), onClick = { vm.newPlaylist(name.trim()); name = "" }) { Icon(Icons.Filled.AddCircle, "Создать плейлист", tint = Color.White) }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Умные миксы", color = Color.White, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartMixCard("На репите", repeatMix.size) { vm.playMix(repeatMix) }
                    SmartMixCard("Ночной вайб", nightMix.size) { vm.playMix(nightMix) }
                }
            }
            if (playlists.isEmpty()) EmptyLibrary("Создайте первый плейлист")
            else LazyVerticalGrid(modifier = Modifier.weight(1f), columns = GridCells.Fixed(2), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 140.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(playlists, key = { it.id }) { playlist ->
                    PlaylistCard(playlist, artworkMap[playlist.id].orEmpty(), artworkRows.count { it.playlistId == playlist.id }, onOpen = { vm.openPlaylist(playlist); onOpenPlaylist(playlist.id) }, onPlay = { vm.playPlaylist(playlist) })
                }
            }
        } else {
            if (tracks.isEmpty()) EmptyLibrary(if (tab == 0) "Здесь появятся ваши любимые треки" else if (tab == 1) "История прослушивания пока пуста" else "Скачанных треков пока нет")
            else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 140.dp)) {
                itemsIndexed(tracks, key = { _, t -> t.id }) { i, track ->
                    TrackRow(track, { vm.player.play(tracks, i) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DownloadTrackButton(vm, track)
                            if (tab == 2) BIconButton(onClick = { vm.removeFromPlaylist(track.id) }) { Icon(Icons.Filled.Close, "Убрать", tint = Color.White) }
                            else BIconButton(onClick = { adding = track }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист", tint = Color.White) }
                        }
                    }
                }
            }
        }
    }
    adding?.let { PlaylistDialog(vm, it) { adding = null } }
    if (importing) PlaylistImportDialog(vm) { importing = false }
}

@Composable private fun PlaylistCard(playlist: PlaylistEntity, covers: List<String>, trackCount: Int, onOpen: () -> Unit, onPlay: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF141418)).clickable(onClick = onOpen).padding(10.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF3B294B), Color(0xFF172E3A))))) {
            if (playlist.customArtUri != null) Cover(playlist.customArtUri, Modifier.fillMaxSize())
            else if (covers.size < 4) Icon(Icons.Filled.MusicNote, null, tint = Color.White.copy(alpha = .8f), modifier = Modifier.align(Alignment.Center).size(48.dp))
            else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f)) { covers.getOrNull(0)?.let { PlaylistTile(it, Modifier.weight(1f)) } ?: PlaylistBlank(Modifier.weight(1f)); covers.getOrNull(1)?.let { PlaylistTile(it, Modifier.weight(1f)) } ?: PlaylistBlank(Modifier.weight(1f)) }
                    Row(Modifier.weight(1f)) { covers.getOrNull(2)?.let { PlaylistTile(it, Modifier.weight(1f)) } ?: PlaylistBlank(Modifier.weight(1f)); covers.getOrNull(3)?.let { PlaylistTile(it, Modifier.weight(1f)) } ?: PlaylistBlank(Modifier.weight(1f)) }
                }
            }
            BIconButton(onClick = onPlay, modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp).size(42.dp).background(Color.White, RoundedCornerShape(50))) { Icon(Icons.Filled.PlayArrow, "Слушать", tint = Color.Black) }
        }
        Spacer(Modifier.height(9.dp))
        Text(playlist.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text("$trackCount треков", color = Color(0xFF92929B), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun PlaylistTile(url: String, modifier: Modifier) {
    AsyncImage(model = ImageRequest.Builder(LocalContext.current).data(url).build(), contentDescription = null, modifier = modifier.fillMaxHeight(), contentScale = ContentScale.Crop)
}
@Composable private fun PlaylistBlank(modifier: Modifier) { Box(modifier.fillMaxHeight().background(Color(0xFF24242B))) }
@Composable private fun EmptyLibrary(message: String) { Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(message, color = Color(0xFF92929B), style = MaterialTheme.typography.bodyLarge) } }

@Composable private fun androidx.compose.foundation.layout.RowScope.SmartMixCard(title: String, count: Int, onClick: () -> Unit) {
    Column(Modifier.weight(1f).padding(vertical = 8.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF17171C)).bounce().clickable(onClick = onClick).padding(14.dp)) { Text(title, color = Color.White, fontWeight = FontWeight.SemiBold); Text("$count треков", color = Color.LightGray, style = MaterialTheme.typography.bodySmall) }
}
