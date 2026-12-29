package com.example.sociomusic.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.*

@Composable
fun StyleScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val player by vm.player.state.collectAsStateWithLifecycle()
    val track = player.track
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Оформление", style = MaterialTheme.typography.headlineMedium)
        Text("Настройте внешний вид плеера. Изменения применяются сразу.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

        Text("Предпросмотр", style = MaterialTheme.typography.titleMedium)
        CoverGradientBackground(track?.artworkUrl, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(22.dp))) {
            Box(Modifier.fillMaxSize()) {
                if (track?.artworkUrl != null) Cover(track.artworkUrl, Modifier.fillMaxSize().blur((s.glassStrength * 18f).dp))
            Row(
                Modifier.fillMaxSize().padding(14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = s.glassStrength))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (track?.artworkUrl != null) Cover(track.artworkUrl, Modifier.size(104.dp).clip(RoundedCornerShape(14.dp)), filter = s.coverFilter)
                else Box(Modifier.size(104.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Palette, null) }
                Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(track?.title ?: "Название трека", style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(track?.artist ?: "Исполнитель", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                        Text("  Предпросмотр", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Акцент из обложки", style = MaterialTheme.typography.titleMedium)
                Text("Палитра текущего трека задаёт цвета фона", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(s.accentFromCover, { vm.update(s.copy(accentFromCover = it)) })
        }
        Options("Цветовая тема", listOf("AMOLED", "Crimson", "Violet", "Aqua", "Sakura"), s.theme.ordinal) {
            vm.update(s.copy(theme = AccentTheme.entries[it]))
        }
        Options("Стиль плеера", listOf("Обычный", "Виниловая пластинка", "На весь экран"), s.playerStyle.ordinal) {
            vm.update(s.copy(playerStyle = PlayerStyle.entries[it]))
        }
        Options("Слайдер перемотки", listOf("Тонкий", "Утолщающийся iOS", "Звуковая волна"), s.slider.ordinal) {
            vm.update(s.copy(slider = SliderStyle.entries[it]))
        }
        Options("Эффекты обложки", listOf("Оригинал", "Чёрно-белый", "Сепия", "Насыщенность +"), s.coverFilter.ordinal) {
            vm.update(s.copy(coverFilter = CoverFilter.entries[it]))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Заголовок по центру", style = MaterialTheme.typography.titleMedium)
                Text("Выключите, чтобы выровнять по левому краю", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(s.centeredTitle, { vm.update(s.copy(centeredTitle = it)) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Сила стекла · ${(s.glassStrength * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            Text("Прозрачность стеклянных карточек и панелей", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = s.glassStrength, onValueChange = { vm.update(s.copy(glassStrength = it)) }, valueRange = 0.15f..0.95f)
        }
    }
}

@Composable
private fun Options(title: String, names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(names) { i, name ->
                FilterChip(i == selected, { onSelect(i) }, { Text(name) }, modifier = Modifier.springPress { onSelect(i) })
            }
        }
    }
}
