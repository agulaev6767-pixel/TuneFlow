package com.example.sociomusic.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.sociomusic.data.local.PlaylistEntity

@Composable
fun PlaylistDetailScreen(vm: MainViewModel, playlist: PlaylistEntity, onBack: () -> Unit) {
    val tracks by vm.playlistTracks.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val filtered = remember(tracks, query) { tracks.filter { query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) } }
    val covers = tracks.mapNotNull { it.artworkUrl }.distinct().take(4)
    LaunchedEffect(playlist.id) { vm.openPlaylist(playlist) }
    Column(Modifier.fillMaxSize().background(Color(0xFF08080A))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Назад", tint = Color.White) }
            Text("Плейлист", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth(.78f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFF33243F), Color(0xFF1D3440))))) {
                        if (covers.isEmpty()) Icon(Icons.Filled.MusicNote, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(72.dp))
                        else Column(Modifier.fillMaxSize()) {
                            Row(Modifier.weight(1f)) { covers.getOrNull(0)?.let { Cover(it, Modifier.weight(1f).fillMaxHeight()) }; covers.getOrNull(1)?.let { Cover(it, Modifier.weight(1f).fillMaxHeight()) } }
                            Row(Modifier.weight(1f)) { covers.getOrNull(2)?.let { Cover(it, Modifier.weight(1f).fillMaxHeight()) }; covers.getOrNull(3)?.let { Cover(it, Modifier.weight(1f).fillMaxHeight()) } }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(playlist.name, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${tracks.size} треков", color = Color(0xFF9A9AA3))
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { vm.playPlaylist(playlist) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black), shape = RoundedCornerShape(50)) { Icon(Icons.Filled.PlayArrow, null); Text("Слушать") }
                        OutlinedButton(onClick = { vm.playPlaylist(playlist, true) }, shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color.White.copy(alpha = .3f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Icon(Icons.Filled.Shuffle, null); Text("Перемешать") }
                    }
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Найти в плейлисте") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
                }
            }
            itemsIndexed(filtered, key = { _, t -> t.id }) { index, track ->
                Row(Modifier.fillMaxWidth().clickable { vm.player.play(filtered, index) }.padding(horizontal = 18.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}", color = Color(0xFF8F8F98), modifier = Modifier.width(28.dp))
                    Cover(track.artworkUrl, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(track.title, color = Color.White, maxLines = 1)
                        Text(track.artist, color = Color(0xFF92929B), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text(if (track.durationSec > 0) time(track.durationSec * 1000) else "—", color = Color(0xFF92929B), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
