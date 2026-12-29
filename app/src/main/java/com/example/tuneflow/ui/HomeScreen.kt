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
fun HomeScreen(vm: MainViewModel) {
    val recent by vm.recent.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val opened by vm.openedPlaylist.collectAsStateWithLifecycle()
    val tracks by vm.playlistTracks.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize()) {
        if (recent.isEmpty() && favorites.isEmpty() && playlists.isEmpty()) {
            item { Text("Найдите первый трек во вкладке «Поиск»", Modifier.padding(16.dp)) }
        }
        if (playlists.isNotEmpty()) {
            item { Header("Плейлисты") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(playlists) { p ->
                        FilterChip(
                            selected = p.id == opened?.id,
                            onClick = { vm.openedPlaylist.value = if (p.id == opened?.id) null else p },
                            label = { Text(p.name) }
                        )
                    }
                }
            }
            if (opened != null) {
                itemsIndexed(tracks) { i, t ->
                    TrackRow(t, { vm.player.play(tracks, i) }) {
                        IconButton(onClick = { vm.removeFromPlaylist(t.id) }) { Icon(Icons.Filled.Close, "Убрать") }
                    }
                }
                item { TextButton(onClick = { vm.deletePlaylist() }) { Text("Удалить плейлист") } }
            }
        }
        section("Недавние", recent.take(10), vm)
        section("Избранное", favorites, vm)
    }
}

@Composable
private fun Header(text: String) = Text(
    text, Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
)

private fun LazyListScope.section(title: String, tracks: List<Track>, vm: MainViewModel) {
    if (tracks.isEmpty()) return
    item { Header(title) }
    itemsIndexed(tracks) { i, t -> TrackRow(t, { vm.player.play(tracks, i) }) }
}
