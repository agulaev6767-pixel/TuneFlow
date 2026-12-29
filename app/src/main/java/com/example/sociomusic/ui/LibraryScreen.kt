package com.example.sociomusic.ui

import androidx.compose.animation.core.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.*

@Composable
fun LibraryScreen(vm: MainViewModel) {
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val opened by vm.openedPlaylist.collectAsStateWithLifecycle()
    val playlistTracks by vm.playlistTracks.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf<Track?>(null) }
    var importing by remember { mutableStateOf(false) }
    val tracks = when (tab) { 0 -> favorites; 1 -> recent; else -> if (opened != null) playlistTracks else emptyList() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Медиатека", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { importing = true }, modifier = Modifier.springPress { importing = true }) { Text("Перенести плейлист") }
        }
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            listOf("Мои треки", "История", "Плейлисты").forEachIndexed { i, title ->
                Tab(tab == i, { tab = i }, text = { Text(title) })
            }
        }
        LazyColumn {
            if (tab == 2) item {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, { name = it }, Modifier.weight(1f), label = { Text("Новый плейлист") }, singleLine = true)
                    TextButton(enabled = name.isNotBlank(), onClick = { vm.newPlaylist(name.trim()); name = "" }) { Text("Создать") }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(playlists) { p ->
                        FilterChip(p.id == opened?.id, { vm.openedPlaylist.value = p }, { Text(p.name) })
                    }
                }
                if (opened != null) TextButton(onClick = { vm.deletePlaylist() }) { Text("Удалить плейлист") }
            }
            if (tracks.isEmpty()) item {
                Text(if (tab == 2) "Выберите плейлист или добавьте в него треки" else "Здесь появятся ваши треки", Modifier.padding(16.dp))
            }
            itemsIndexed(tracks) { i, t ->
                TrackRow(t, { vm.player.play(tracks, i) }) {
                    if (tab == 2) IconButton(onClick = { vm.removeFromPlaylist(t.id) }) { Icon(Icons.Filled.Close, "Убрать") }
                    else IconButton(onClick = { adding = t }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист") }
                }
            }
        }
    }
    adding?.let { PlaylistDialog(vm, it) { adding = null } }
    if (importing) PlaylistImportDialog(vm) { importing = false }
}
