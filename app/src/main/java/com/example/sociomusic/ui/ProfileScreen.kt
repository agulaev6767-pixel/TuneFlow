package com.example.sociomusic.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.*

@Composable
fun ProfileScreen(vm: MainViewModel, onBack: () -> Unit, onOpenWrapped: () -> Unit = {}) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var logoTaps by remember { mutableIntStateOf(0) }
    var secretUnlocked by remember { mutableStateOf(false) }
    val history by vm.historyCount.collectAsStateWithLifecycle()
    val favorites by vm.favoriteCount.collectAsStateWithLifecycle()
    val playlists by vm.playlistCount.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val profilePrefs = remember { ctx.getSharedPreferences("profile", android.content.Context.MODE_PRIVATE) }
    var username by remember { mutableStateOf(profilePrefs.getString("username", "Меломан") ?: "Меломан") }
    var editing by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { vm.exportBackup() }.onSuccess { json ->
                runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) } ?: error("Не удалось открыть файл") }
                    .onSuccess { Toast.makeText(context, "Резервная копия сохранена", Toast.LENGTH_SHORT).show() }
                    .onFailure { Toast.makeText(context, "Ошибка экспорта: ${it.message}", Toast.LENGTH_LONG).show() }
            }.onFailure { Toast.makeText(context, "Ошибка экспорта: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Не удалось прочитать файл") }
                .onSuccess { json -> runCatching { vm.importBackup(json) }.onSuccess { Toast.makeText(context, "Данные импортированы", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Ошибка импорта: ${it.message}", Toast.LENGTH_LONG).show() } }
                .onFailure { Toast.makeText(context, "Ошибка чтения: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    val update: (AppSettings) -> Unit = vm::update
    val btPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) update(settings.copy(btAutoWave = true))
        else Toast.makeText(context, "Нужно разрешение «Устройства поблизости»", Toast.LENGTH_LONG).show()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF08080A))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            BIconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Назад", tint = Color.White) }
            Text("Профиль и настройки", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f).bounce().clickable { logoTaps++; if (logoTaps >= 7) { logoTaps = 0; vm.update(settings.copy(cyberCassette = !settings.cyberCassette)); secretUnlocked = true } })
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).bounce().clickable(onClick = onOpenWrapped),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = .18f))
            ) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF6D2D91), Color(0xFFCB4777), Color(0xFFED9A4A)))).padding(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ТВОЯ МУЗЫКАЛЬНАЯ ИСТОРИЯ", color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        Text("Твои музыкальные итоги", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text("День, месяц и год — в 8 ярких историях", color = Color.White.copy(alpha = .86f), style = MaterialTheme.typography.bodyMedium)
                        Text("СМОТРЕТЬ ИТОГИ  →", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF141418)), shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = .08f))) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFF292930)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    if (editing) {
                        OutlinedTextField(username, { username = it.take(32) }, singleLine = true, label = { Text("Имя") })
                        BTextButton(onClick = { profilePrefs.edit().putString("username", username.trim().ifBlank { "Меломан" }).apply(); editing = false }) { Text("Сохранить") }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(username, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        BIconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Изменить имя", tint = Color.LightGray) }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatValue(history.toString(), "Прослушано")
                        StatValue(favorites.toString(), "Избранное")
                        StatValue(playlists.toString(), "Плейлисты")
                    }
                }
            }
            SettingsGroup("Плеер") {
                SwitchSetting("Автозапуск волны при подключении Bluetooth-наушников", settings.btAutoWave) { on ->
                    if (on && android.os.Build.VERSION.SDK_INT >= 31 && context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) btPermission.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                    else update(settings.copy(btAutoWave = on))
                }
                EnumSetting("Стиль плеера", settings.playerStyle, listOf(PlayerStyle.NORMAL to "Обычный", PlayerStyle.VINYL to "Пластинка", PlayerStyle.FULL to "Большой")) { update(settings.copy(playerStyle = it)) }
                EnumSetting("Тип слайдера", settings.slider, listOf(SliderStyle.THIN to "Тонкий", SliderStyle.IOS to "iOS", SliderStyle.WAVE to "Волновой")) { update(settings.copy(slider = it)) }
                EnumSetting("Выравнивание заголовка", settings.centeredTitle, listOf(true to "По центру", false to "Слева")) { update(settings.copy(centeredTitle = it)) }
            }
            SettingsGroup("Обложка и интерфейс") {
                SwitchSetting("Автоцвет из обложки", settings.accentFromCover) { update(settings.copy(accentFromCover = it)) }
                EnumSetting("Тема", settings.theme, AccentTheme.entries.map { it to when (it) { AccentTheme.AMOLED -> "AMOLED"; AccentTheme.CRIMSON -> "Crimson"; AccentTheme.VIOLET -> "Violet"; AccentTheme.AQUA -> "Aqua"; AccentTheme.SAKURA -> "Sakura" } }) { update(settings.copy(theme = it)) }
                EnumSetting("Эффект обложки", settings.coverFilter, listOf(CoverFilter.NONE to "Оригинал", CoverFilter.MONO to "Ч/Б", CoverFilter.SEPIA to "Сепия", CoverFilter.SATURATE to "Насыщенность")) { update(settings.copy(coverFilter = it)) }
                SliderSetting("Прозрачность стекла", settings.glassOpacity, "${(settings.glassOpacity * 100).toInt()}%") { update(settings.copy(glassOpacity = it)) }
                SliderSetting("Сила размытия", settings.glassBlur, "${(settings.glassBlur * 100).toInt()}%") { update(settings.copy(glassBlur = it)) }
            }
            SettingsGroup("Аудио и источники") {
                EnumSetting("Приоритет поиска", settings.searchPriority, listOf(SearchPriority.ALL to "Все источники", SearchPriority.SOUNDCLOUD to "Только SoundCloud", SearchPriority.YOUTUBE_MUSIC to "YouTube Music")) { update(settings.copy(searchPriority = it)) }
                EnumSetting("Качество звука", settings.audioQuality, listOf(AudioQuality.AUTO to "Автоматически", AudioQuality.HIGH to "Высокое", AudioQuality.STANDARD to "Стандартное")) { update(settings.copy(audioQuality = it)) }
                SwitchSetting("Автопоиск текстов песен", settings.autoLyrics) { update(settings.copy(autoLyrics = it)) }
            }
            SettingsGroup("Хранилище и данные") {
                SettingAction("Очистить историю прослушивания", Icons.Filled.DeleteSweep) { showClear = true }
                SettingAction("Экспортировать резервную копию", Icons.Filled.FileUpload) { exportLauncher.launch("sociomusic-backup.json") }
                SettingAction("Импортировать резервную копию", Icons.Filled.FileDownload) { importLauncher.launch(arrayOf("application/json", "text/*")) }
                Text("Экспорт включает треки, избранное, историю и плейлисты. Импорт объединяет данные с текущей библиотекой.", color = Color(0xFF85858D), style = MaterialTheme.typography.bodySmall)
                val cacheSize = remember { context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
                Text("Размер локального кэша: ${android.text.format.Formatter.formatShortFileSize(context, cacheSize)}", color = Color(0xFF85858D), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
    if (secretUnlocked) BAlertDialog(onDismissRequest = { secretUnlocked = false }, title = { Text("Секретный режим") }, text = { Text(if (settings.cyberCassette) "Cyber Cassette включена" else "Cyber Cassette выключена") }, confirmButton = { BTextButton(onClick = { secretUnlocked = false }) { Text("ОК") } })
    if (showClear) BAlertDialog(onDismissRequest = { showClear = false }, title = { Text("Очистить историю?") }, text = { Text("История прослушивания будет удалена. Избранное и плейлисты останутся." ) }, confirmButton = { BTextButton(onClick = { vm.clearHistory(); showClear = false }) { Text("Очистить") } }, dismissButton = { BTextButton(onClick = { showClear = false }) { Text("Отмена") } })
}

@Composable private fun StatValue(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(label, color = Color(0xFF9A9AA3), style = MaterialTheme.typography.labelSmall) }
}

@Composable private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF141418)).border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable private fun SwitchSetting(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(title, color = Color.White, modifier = Modifier.weight(1f)); Switch(checked, onChange, Modifier.bounce()) }
}

@Composable private fun <T> EnumSetting(title: String, selected: T, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(title, color = Color(0xFFB9B9C1), style = MaterialTheme.typography.labelLarge)
        Box {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF202026)).bounce().clickable { expanded = true }.padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(options.firstOrNull { it.first == selected }?.second ?: "—", color = Color.White, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ExpandMore, null, tint = Color.White)
            }
            DropdownMenu(expanded, { expanded = false }, Modifier.popIn()) { options.forEach { (value, label) -> DropdownMenuItem(modifier = Modifier.bounce(), text = { Text(label) }, onClick = { onSelect(value); expanded = false }) } }
        }
    }
}

@Composable private fun SliderSetting(title: String, value: Float, valueLabel: String, onChange: (Float) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(title, color = Color.White, modifier = Modifier.weight(1f)); Text(valueLabel, color = Color(0xFF9D9DA6)) }
        Slider(value, onChange, valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White))
    }
}

@Composable private fun SettingAction(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).bounce().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Color.White); Spacer(Modifier.width(12.dp)); Text(title, color = Color.White, modifier = Modifier.weight(1f)); Icon(Icons.Filled.ChevronRight, null, tint = Color.Gray) }
}
