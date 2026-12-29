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
fun StyleScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Оформление", style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Акцентный цвет из обложки", Modifier.weight(1f))
            Switch(s.accentFromCover, { vm.update(s.copy(accentFromCover = it)) })
        }
        Options("Тема", listOf("AMOLED", "Crimson", "Violet", "Aqua", "Sakura"), s.theme.ordinal) {
            vm.update(s.copy(theme = AccentTheme.entries[it]))
        }
        Options("Обложка в плеере", listOf("Без фильтра", "Чёрно-белая", "Размытая"), s.coverFilter.ordinal) {
            vm.update(s.copy(coverFilter = CoverFilter.entries[it]))
        }
        Options("Стиль плеера", listOf("Обычный", "Пластинка", "Большой"), s.playerStyle.ordinal) {
            vm.update(s.copy(playerStyle = PlayerStyle.entries[it]))
        }
        Options("Полоса перемотки", listOf("Тонкая", "iOS", "Волна"), s.slider.ordinal) {
            vm.update(s.copy(slider = SliderStyle.entries[it]))
        }
    }
}

@Composable
private fun Options(title: String, names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(names) { i, name -> FilterChip(i == selected, { onSelect(i) }, { Text(name) }) }
    }
}
