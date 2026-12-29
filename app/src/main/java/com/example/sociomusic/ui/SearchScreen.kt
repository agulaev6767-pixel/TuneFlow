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
fun SearchScreen(vm: MainViewModel, onOpenPlaylist: (Long) -> Unit = {}) {
    val query by vm.query.collectAsStateWithLifecycle()
    val state by vm.search.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("Все") }
    var adding by remember { mutableStateOf<Track?>(null) }
    val artists = state.results.map { it.artist }.distinct()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp)) {
        item {
            OutlinedTextField(
                query, { vm.query.value = it }, Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("Трек или артист") },
                leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Все", "Треки", "Артисты", "Плейлисты")) { name ->
                    FilterChip(filter == name, { filter = name }, { Text(name) })
                }
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { Text("Поиск не удался: $it", Modifier.padding(16.dp)) }
        }
        if (query.isBlank() && filter != "Плейлисты") {
            items(listOf("Новинки музыки", "Русский рэп", "Deep house", "Инди", "Саундтреки")) { pick ->
                Card(onClick = { vm.query.value = pick }, modifier = Modifier.fillMaxWidth().padding(16.dp, 6.dp)) {
                    Text(pick, Modifier.padding(24.dp), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        if (filter == "Все" || filter == "Артисты") {
            items(if (filter == "Все") artists.take(3) else artists) { artist ->
                TextButton(onClick = { vm.query.value = artist; filter = "Треки" }) { Text("Артист: $artist") }
            }
        }
        if (filter == "Все" || filter == "Плейлисты") {
            items(playlists.filter { it.name.contains(query, ignoreCase = true) }) { p ->
                TextButton(onClick = { vm.openPlaylist(p); onOpenPlaylist(p.id) }) { Text("Мой плейлист: ${p.name}") }
            }
        }
        if (filter == "Все" || filter == "Треки") {
            itemsIndexed(state.results) { i, t ->
                TrackRow(t, { vm.player.play(state.results, i) }) {
                    IconButton(onClick = { adding = t }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист") }
                }
            }
        }
    }
    adding?.let { PlaylistDialog(vm, it) { adding = null } }

}
