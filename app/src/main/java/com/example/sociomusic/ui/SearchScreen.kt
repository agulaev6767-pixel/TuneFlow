package com.example.sociomusic.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.Track

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun SearchScreen(vm: MainViewModel, onOpenPlaylist: (Long) -> Unit = {}) {
    val query by vm.query.collectAsStateWithLifecycle()
    val state by vm.search.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val history by vm.recentSearches.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("Все") }
    var adding by remember { mutableStateOf<Track?>(null) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val artists = state.results.map { it.artist }.distinct()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp)) {
        item {
            OutlinedTextField(query, { vm.query.value = it }, Modifier.fillMaxWidth().padding(16.dp), placeholder = { Text("Трек или артист") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { vm.recordSearch(query); focus.clearFocus() }), leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
            if (query.isNotBlank()) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Все", "Треки", "Артисты", "Плейлисты")) { name -> BFilterChip(filter == name, { filter = name }, { Text(name) }) }
            }
            if (query.isNotBlank() && state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (query.isNotBlank()) state.error?.let { Text("Поиск не удался: $it", Modifier.padding(16.dp)) }
        }
        if (query.isBlank()) {
            if (history.isEmpty()) item { Text("Здесь появятся ваши запросы", Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Недавние запросы", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        BTextButton(onClick = { vm.clearSearches() }) { Text("Очистить") }
                    }
                }
                items(history, key = { it }) { term ->
                    Row(Modifier.animateItem().fillMaxWidth().bounce().clickable { vm.query.value = term }.padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(term, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                        BIconButton(onClick = { vm.removeSearch(term) }) { Icon(Icons.Filled.Close, "Удалить запрос", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
        if (query.isNotBlank()) {
        if (filter == "Все" || filter == "Артисты") {
            items(if (filter == "Все") artists.take(3) else artists) { artist -> BTextButton(onClick = { vm.query.value = artist; filter = "Треки" }) { Text("Артист: $artist") } }
        }
        if (filter == "Все" || filter == "Плейлисты") {
            items(playlists.filter { it.name.contains(query, ignoreCase = true) }, key = { it.id }) { p -> BTextButton(onClick = { vm.openPlaylist(p); onOpenPlaylist(p.id) }) { Text("Мой плейлист: ${p.name}") } }
        }
        if (filter == "Все" || filter == "Треки") {
            itemsIndexed(state.results, key = { _, t -> t.id }) { i, t -> TrackRow(t, { vm.recordSearch(query); vm.player.play(state.results, i) }) { DownloadTrackButton(vm, t); BIconButton(onClick = { adding = t }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "В плейлист") } } }
        }
        }
    }
    adding?.let { PlaylistDialog(vm, it) { adding = null } }
}
