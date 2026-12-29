package com.example.sociomusic.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.local.PlaylistEntity
import java.io.File

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
fun PlaylistDetailScreen(vm: MainViewModel, playlist: PlaylistEntity, onBack: () -> Unit) {
    val context = LocalContext.current
    val tracks by vm.playlistTracks.collectAsStateWithLifecycle()
    val results by vm.search.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var showEdit by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    val filtered = remember(tracks, query) { tracks.filter { query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) } }
    val covers = tracks.mapNotNull { it.artworkUrl }.distinct().take(4)
    LaunchedEffect(playlist.id) { vm.openPlaylist(playlist) }
    Column(Modifier.fillMaxSize().background(Color(0xFF08080A))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Назад", tint = Color.White) }
            Text("Плейлист", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { showEdit = true }, modifier = Modifier.springPress { showEdit = true }) { Icon(Icons.Filled.Edit, "Изменить", tint = Color.White) }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth(.78f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFF33243F), Color(0xFF1D3440))))) {
                        if (playlist.customArtUri != null) Cover(playlist.customArtUri, Modifier.fillMaxSize())
                        else if (covers.isEmpty()) Icon(Icons.Filled.MusicNote, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(72.dp))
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
                        Button(onClick = { vm.playPlaylist(playlist) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black), shape = RoundedCornerShape(50), modifier = Modifier.springPress { vm.playPlaylist(playlist) }) { Icon(Icons.Filled.PlayArrow, null); Text("Слушать") }
                        OutlinedButton(onClick = { vm.playPlaylist(playlist, true) }, shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color.White.copy(alpha = .3f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), modifier = Modifier.springPress { vm.playPlaylist(playlist, true) }) { Icon(Icons.Filled.Shuffle, null); Text("Перемешать") }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth().springPress { showAdd = true }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Icon(Icons.Filled.Add, null); Text("Добавить треки") }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Найти в плейлисте") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
                }
            }
            itemsIndexed(filtered, key = { _, t -> t.id }) { index, track ->
                Row(Modifier.animateItem().fillMaxWidth().clickable { vm.player.play(filtered, index) }.padding(horizontal = 18.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}", color = Color(0xFF8F8F98), modifier = Modifier.width(28.dp))
                    Cover(track.artworkUrl, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(track.title, color = Color.White, maxLines = 1)
                        Text(track.artist, color = Color(0xFF92929B), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text(if (track.durationSec > 0) time(track.durationSec * 1000) else "—", color = Color(0xFF92929B), style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = { vm.removeTrackFromPlaylist(playlist.id, track.id) }, modifier = Modifier.springPress { vm.removeTrackFromPlaylist(playlist.id, track.id) }) { Icon(Icons.Filled.Close, "Удалить из плейлиста", tint = Color(0xFFAAAAAF)) }
                }
            }
        }
    }
    if (showEdit) PlaylistEditDialog(playlist, onDismiss = { showEdit = false }) { name, uri -> vm.renamePlaylist(playlist, name, uri); showEdit = false }
    if (showAdd) ModalBottomSheet(onDismissRequest = { showAdd = false }, containerColor = Color(0xFF151519)) {
        var searchText by remember { mutableStateOf("") }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Text("Добавить треки", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(searchText, { searchText = it; vm.query.value = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp), placeholder = { Text("Поиск по библиотеке и онлайн") }, singleLine = true)
            if (results.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
                items(results.results.distinctBy { it.id }, key = { it.id }) { track ->
                    Row(Modifier.animateItem().fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Cover(track.artworkUrl, Modifier.size(44.dp).clip(RoundedCornerShape(9.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { Text(track.title, color = Color.White, maxLines = 1); Text(track.artist, color = Color.Gray, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                        IconButton(onClick = { vm.addToPlaylist(playlist.id, track) }) { Icon(Icons.Filled.AddCircle, "Добавить", tint = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun PlaylistEditDialog(playlist: PlaylistEntity, onDismiss: () -> Unit, onSave: (String, String?) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(playlist.name) }
    var art by remember { mutableStateOf(playlist.customArtUri) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            runCatching {
                val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
                val dest = File(dir, "playlist_${playlist.id}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(it)?.use { input -> dest.outputStream().use { output -> input.copyTo(output) } }
                art = Uri.fromFile(dest).toString()
            }
        }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Изменить плейлист") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (art != null) Cover(art, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
                OutlinedButton(onClick = { picker.launch("image/*") }) { Icon(Icons.Filled.Image, null); Spacer(Modifier.width(6.dp)); Text("Выбрать фото с устройства") }
            }
            if (art != null) TextButton(onClick = { art = null }) { Text("Убрать свою обложку") }
        }
    }, confirmButton = { TextButton(onClick = { onSave(name, art) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}
