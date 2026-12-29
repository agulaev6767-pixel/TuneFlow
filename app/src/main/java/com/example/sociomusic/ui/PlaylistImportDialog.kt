package com.example.sociomusic.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PlaylistImportDialog(vm: MainViewModel, close: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    val busy by vm.playlistImportBusy.collectAsStateWithLifecycle()
    val status by vm.playlistImportStatus.collectAsStateWithLifecycle()
    BAlertDialog(
        onDismissRequest = { if (!busy) { vm.clearPlaylistImportStatus(); close() } },
        title = { Text("Перенести плейлист") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TabRow(selectedTabIndex = mode) {
                    Tab(mode == 0, { mode = 0 }, text = { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Icon(Icons.Filled.Link, null); Spacer(Modifier.width(6.dp)); Text("По ссылке") } })
                    Tab(mode == 1, { mode = 1 }, text = { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Icon(Icons.Filled.TextSnippet, null); Spacer(Modifier.width(6.dp)); Text("Списком") } })
                }
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Название (необязательно)") }, singleLine = true)
                if (mode == 0) {
                    OutlinedTextField(
                        url, { url = it }, Modifier.fillMaxWidth(),
                        label = { Text("Ссылка YouTube Music / SoundCloud") },
                        placeholder = { Text("https://soundcloud.com/user/sets/playlist") },
                        minLines = 2
                    )
                    Text("Поддерживаются публичные плейлисты YouTube Music и SoundCloud. Недоступные элементы пропускаются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlinedTextField(
                        text, { text = it }, Modifier.fillMaxWidth(),
                        label = { Text("Артист - Название") },
                        placeholder = { Text("The Weeknd - Blinding Lights\nDaft Punk - Instant Crush") },
                        minLines = 6
                    )
                    Text("Одна композиция на строку. Приложение сначала ищет совпадения в SoundCloud и добавляет найденные треки в новый плейлист.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            BTextButton(enabled = !busy && (if (mode == 0) url.isNotBlank() else text.isNotBlank()), onClick = {
                if (mode == 0) vm.importPlaylistFromUrl(url.trim(), name.trim())
                else vm.importPlaylistFromText(name.trim(), text)
            }) { Text(if (busy) "Импорт…" else "Импортировать") }
        },
        dismissButton = { BTextButton(enabled = !busy, onClick = { vm.clearPlaylistImportStatus(); close() }) { Text("Закрыть") } }
    )
}
