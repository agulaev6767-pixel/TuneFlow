package com.example.sociomusic.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.local.ListenEventEntity
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.time.*
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.launch

private enum class WrappedPeriod(val label: String) { DAY("Сегодня"), MONTH("Месяц"), YEAR("Год") }
private data class ArtistStat(val name: String, val plays: Int, val minutes: Long, val art: String?)
private data class TrackStat(val title: String, val artist: String, val plays: Int, val minutes: Long, val art: String?)
private data class WrappedStats(
    val events: List<ListenEventEntity>, val minutes: Long, val artists: List<ArtistStat>, val tracks: List<TrackStat>,
    val soundCloud: Int, val youtube: Int, val hours: Map<Int, Int>, val genres: List<String>
) {
    val topArtist get() = artists.firstOrNull()
    val topTrack get() = tracks.firstOrNull()
    val totalPlays get() = events.size
    val peakHour get() = hours.maxByOrNull { it.value }?.key ?: 0
    val soundCloudPercent get() = if (soundCloud + youtube == 0) 0 else soundCloud * 100 / (soundCloud + youtube)
}

private fun aggregate(events: List<ListenEventEntity>): WrappedStats {
    val artists = events.groupBy { it.artist.ifBlank { "Неизвестный артист" } }.map { (name, rows) ->
        ArtistStat(name, rows.size, rows.sumOf { it.durationPlayedMs } / 60_000, rows.firstNotNullOfOrNull { it.artUrl })
    }.sortedByDescending { it.plays }.take(5)
    val tracks = events.groupBy { it.trackId }.map { (_, rows) ->
        val first = rows.first()
        TrackStat(first.title, first.artist, rows.size, rows.sumOf { it.durationPlayedMs } / 60_000, first.artUrl)
    }.sortedWith(compareByDescending<TrackStat> { it.plays }.thenByDescending { it.minutes }).take(5)
    val sourceRows = events.groupBy { it.source.lowercase() }
    val sc = sourceRows.filterKeys { it.contains("soundcloud") }.values.sumOf { it.size }
    val yt = sourceRows.filterKeys { it.contains("youtube") || it.contains("music") }.values.sumOf { it.size }
    val words = listOf(
        "Андеграунд-рэп" to listOf("rap", "hip-hop", "drill", "trap", "рэп", "хип-хоп", "drill"),
        "Инди / Лоу-фай" to listOf("indie", "lofi", "lo-fi", "bedroom", "инди", "lo fi"),
        "Speed Up / Nightcore" to listOf("speed up", "sped up", "nightcore", "slowed", "reverb"),
        "Электроника" to listOf("techno", "house", "edm", "electro", "synth"),
        "Альтернатива" to listOf("alternative", "alt rock", "indie rock", "альтернатива")
    )
    val genreCounts = words.map { (genre, keys) -> genre to events.count { e -> keys.any { k -> (e.title + " " + e.artist).contains(k, true) } } }
        .filter { it.second > 0 }.sortedByDescending { it.second }.take(3).map { it.first }
    return WrappedStats(events, events.sumOf { it.durationPlayedMs } / 60_000, artists, tracks, sc, yt,
        events.groupingBy { it.hourOfDay.coerceIn(0, 23) }.eachCount(), genreCounts.ifEmpty { listOf("Разнообразный вкус") })
}

private fun periodBounds(period: WrappedPeriod): Pair<Long, Long> {
    val now = LocalDate.now()
    val start = when (period) {
        WrappedPeriod.DAY -> now
        WrappedPeriod.MONTH -> now.withDayOfMonth(1)
        WrappedPeriod.YEAR -> now.withDayOfYear(1)
    }.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endDate = when (period) {
        WrappedPeriod.DAY -> now.plusDays(1)
        WrappedPeriod.MONTH -> now.plusMonths(1).withDayOfMonth(1)
        WrappedPeriod.YEAR -> now.plusYears(1).withDayOfYear(1)
    }
    return start to endDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

@Composable
fun WrappedScreen(vm: MainViewModel, onClose: () -> Unit) {
    var period by remember { mutableStateOf(WrappedPeriod.DAY) }
    var index by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var events by remember { mutableStateOf(emptyList<ListenEventEntity>()) }
    val context = LocalContext.current
    val shareScope = rememberCoroutineScope()
    LaunchedEffect(period) {
        loading = true
        val (from, until) = periodBounds(period)
        events = runCatching { vm.listenEventsBetween(from, until) }.getOrDefault(emptyList())
        loading = false
        index = 0
    }
    LaunchedEffect(index, paused, loading) {
        if (!paused && !loading) {
            delay(7_000)
            if (index < 7) index++ else onClose()
        }
    }
    val stats = remember(events) { aggregate(events) }
    val gradients = listOf(
        listOf(Color(0xFF35105C), Color(0xFFCB3D70)), listOf(Color(0xFF102E56), Color(0xFF12A6A0)),
        listOf(Color(0xFF3B174C), Color(0xFF7C4DFF)), listOf(Color(0xFF5A1C2A), Color(0xFFF08A4B)),
        listOf(Color(0xFF102B35), Color(0xFF3D8C91)), listOf(Color(0xFF2C174A), Color(0xFFDF4B85)),
        listOf(Color(0xFF172A4A), Color(0xFF5D4BB7)), listOf(Color(0xFF2D1246), Color(0xFFB63C8C))
    )
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(gradients[index][0], gradients[index][1])))) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.White.copy(alpha = .14f), Color.Transparent), radius = 1100f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                repeat(8) { i ->
                    val bar = remember(index, i) { Animatable(if (i < index) 1f else 0f) }
                    LaunchedEffect(index, paused, i) {
                        if (i < index) bar.snapTo(1f)
                        else if (i > index || paused) bar.snapTo(0f)
                        else bar.animateTo(1f, tween(7_000, easing = FastOutSlowInEasing))
                    }
                    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = .28f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(bar.value.coerceIn(0f, 1f)).background(Color.White))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("SOCIO RECAP", color = Color.White.copy(alpha = .78f), fontWeight = FontWeight.Black, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                BIconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Закрыть", tint = Color.White) }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WrappedPeriod.entries.forEach { p ->
                    val selected = p == period
                    BTextButton(onClick = { period = p }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColors(containerColor = if (selected) Color.White else Color.White.copy(alpha = .12f), contentColor = if (selected) Color(0xFF101014) else Color.White)) {
                        Text(p.label, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
            else AnimatedContent(
                index,
                modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(index) {
                    val widthPx = size.width.toFloat()
                    detectTapGestures(onPress = {
                        paused = true
                        try { awaitRelease() } finally { paused = false }
                    }, onTap = { offset ->
                        if (widthPx > 0f) {
                            if (offset.x < widthPx * .35f) index = (index - 1).coerceAtLeast(0)
                            else index = (index + 1).coerceAtMost(7)
                        }
                    })
                },
                label = "wrapped-slide"
            ) { page ->
                WrappedSlide(page, period, stats, modifier = Modifier.fillMaxSize())
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1} / 8", color = Color.White.copy(alpha = .65f), fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                if (index == 7) Button(onClick = { shareScope.launch { shareWrappedCard(context, period.label, stats) } }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF101014))) {
                    Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text("Поделиться итогами")
                } else Text("Нажми справа, чтобы продолжить  ›", color = Color.White.copy(alpha = .7f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun WrappedSlide(page: Int, period: WrappedPeriod, s: WrappedStats, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
        when (page) {
            0 -> {
                Text("ТВОЙ ЗВУК ЗА ${period.label.uppercase()}", color = Color.White.copy(alpha = .75f), fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(18.dp)); Text(formatMinutes(s.minutes), color = Color.White, fontSize = 58.sp, lineHeight = 62.sp, fontWeight = FontWeight.Black)
                Text("в музыке", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(24.dp)); Text("${s.totalPlays} прослушиваний", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(if (s.minutes > 0) "Это как слушать музыку ${maxOf(1, s.minutes / 45)} альбомных сессий подряд" else "Твоя музыкальная история только начинается", color = Color.White.copy(alpha = .78f), fontSize = 16.sp)
            }
            1 -> {
                Text("ТВОЙ ГЛАВНЫЙ АРТИСТ", color = Color.White.copy(alpha = .75f), letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(20.dp)); s.topArtist?.art?.let { Cover(it, Modifier.size(230.dp).clip(RoundedCornerShape(28.dp))) } ?: EmptyArtwork(230.dp)
                Spacer(Modifier.height(18.dp)); Text(s.topArtist?.name ?: "Пока без фаворита", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${s.topArtist?.plays ?: 0} прослушиваний", color = Color.White, fontSize = 20.sp)
                Text(if (s.totalPlays > 0) "Абсолютный фаворит твоего эфира" else "Добавь любимые треки — и здесь появится твой артист", color = Color.White.copy(alpha = .78f))
            }
            2 -> {
                Text("ТВОИ ТОП-5 АРТИСТОВ", color = Color.White.copy(alpha = .75f), letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(20.dp))
                if (s.artists.isEmpty()) EmptyMessage() else s.artists.forEachIndexed { i, a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("#${i + 1}", color = Color.White.copy(alpha = .7f), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                        if (a.art != null) Cover(a.art, Modifier.size(48.dp).clip(CircleShape)) else EmptyArtwork(48.dp, CircleShape)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(a.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1); Text("${a.plays} треков • ${a.minutes} мин", color = Color.White.copy(alpha = .7f), fontSize = 13.sp) }
                    }
                }
            }
            3 -> {
                Text("ТРЕК НА РЕПИТЕ", color = Color.White.copy(alpha = .75f), letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(22.dp)); s.topTrack?.art?.let { Cover(it, Modifier.size(250.dp).clip(RoundedCornerShape(28.dp))) } ?: EmptyArtwork(250.dp)
                Spacer(Modifier.height(18.dp)); Text(s.topTrack?.title ?: "Твой следующий любимый трек", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(s.topTrack?.artist ?: "", color = Color.White.copy(alpha = .78f), fontSize = 18.sp)
                Spacer(Modifier.height(10.dp)); Text("${s.topTrack?.plays ?: 0} запусков • ${s.topTrack?.minutes ?: 0} минут", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            4 -> {
                Text("САМЫЕ ЗАЕЗЖЕННЫЕ", color = Color.White.copy(alpha = .75f), letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                if (s.tracks.isEmpty()) EmptyMessage() else s.tracks.forEachIndexed { i, t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = Color.White.copy(alpha = .7f), fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(30.dp))
                        if (t.art != null) Cover(t.art, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))) else EmptyArtwork(48.dp, RoundedCornerShape(10.dp))
                        Column(Modifier.weight(1f).padding(start = 10.dp)) { Text(t.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1); Text(t.artist, color = Color.White.copy(alpha = .7f), fontSize = 12.sp, maxLines = 1) }
                        Text("${t.plays}×", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            5 -> {
                Text("АНДЕГРАУНД ИЛИ МЕЙНСТРИМ?", color = Color.White.copy(alpha = .75f), letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(30.dp)); Text("${s.soundCloudPercent}%", color = Color.White, fontSize = 62.sp, fontWeight = FontWeight.Black)
                Text("SoundCloud • ремиксы и андеграунд", color = Color.White, fontSize = 17.sp)
                Spacer(Modifier.height(18.dp)); Box(Modifier.fillMaxWidth().height(18.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))) {
                    Row(Modifier.fillMaxSize()) { Box(Modifier.fillMaxHeight().fillMaxWidth(s.soundCloudPercent / 100f).background(Color(0xFFFF8B4D))); Box(Modifier.fillMaxHeight().weight(1f).background(Color(0xFF63D8D1))) }
                }
                Spacer(Modifier.height(14.dp)); Text("${100 - s.soundCloudPercent}% YouTube Music • официальные релизы", color = Color.White, fontSize = 16.sp)
                Spacer(Modifier.height(26.dp)); Text(when { s.soundCloudPercent >= 65 -> "Искатель андеграунда"; s.soundCloudPercent <= 35 -> "Ценитель классики"; else -> "Меломан баланса" }, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
                if (s.soundCloud + s.youtube == 0) Text("Пока недостаточно данных об источниках", color = Color.White.copy(alpha = .7f))
            }
            6 -> {
                Text("ТВОЙ МУЗЫКАЛЬНЫЙ ХАРАКТЕР", color = Color.White.copy(alpha = .75f), letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(22.dp)); s.genres.forEachIndexed { i, genre -> Text("${i + 1}. $genre", color = Color.White, fontSize = if (i == 0) 29.sp else 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(vertical = 7.dp)) }
                Spacer(Modifier.height(26.dp)); Text("ТВОЁ ВРЕМЯ", color = Color.White.copy(alpha = .75f), letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Text("${s.peakHour.toString().padStart(2, '0')}:00 – ${((s.peakHour + 3) % 24).toString().padStart(2, '0')}:00", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text(if (s.events.isEmpty()) "Ждём первые музыкальные сессии" else "В этот час музыка звучала чаще всего", color = Color.White.copy(alpha = .78f))
            }
            else -> {
                Text("ТВОЙ МУЗЫКАЛЬНЫЙ ПОРТРЕТ", color = Color.White.copy(alpha = .75f), letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(20.dp)); s.topTrack?.art?.let { Cover(it, Modifier.size(130.dp).clip(RoundedCornerShape(22.dp))) } ?: EmptyArtwork(130.dp)
                Spacer(Modifier.height(16.dp)); Text(formatMinutes(s.minutes), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Black)
                Text("в музыке • ${s.totalPlays} прослушиваний", color = Color.White, fontSize = 16.sp)
                Spacer(Modifier.height(18.dp)); Text("АРТИСТ №1", color = Color.White.copy(alpha = .65f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(s.topArtist?.name ?: "Пока не выбран", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("ТРЕК №1", color = Color.White.copy(alpha = .65f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                Text(s.topTrack?.title ?: "Музыка впереди", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("ЖАНР: ${s.genres.first()}", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

@Composable private fun EmptyMessage() { Text("Пока мало данных. Продолжай слушать — скоро здесь появится твой рейтинг.", color = Color.White.copy(alpha = .75f), fontSize = 17.sp) }
@Composable private fun EmptyArtwork(size: androidx.compose.ui.unit.Dp, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp)) { Box(Modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(Color(0xFF27234A), Color(0xFF7A315F)))), contentAlignment = Alignment.Center) { Text("♪", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Black) } }
private fun formatMinutes(minutes: Long): String = if (minutes >= 60) "${minutes / 60} ч ${minutes % 60} мин" else "$minutes мин"

private suspend fun shareWrappedCard(context: android.content.Context, period: String, s: WrappedStats) {
    runCatching {
        val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(android.graphics.Color.rgb(24, 12, 45))
        paint.shader = android.graphics.LinearGradient(0f, 0f, 1080f, 1350f, android.graphics.Color.rgb(196, 54, 118), android.graphics.Color.rgb(35, 91, 150), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 1080f, 1350f, paint); paint.shader = null
        val artUrl = s.topTrack?.art
        if (!artUrl.isNullOrBlank()) {
            val request = ImageRequest.Builder(context).data(artUrl).size(480).allowHardware(false).build()
            val loaded = SingletonImageLoader.get(context).execute(request) as? SuccessResult
            if (loaded != null) {
                val art = loaded.image.toBitmap()
                val destination = android.graphics.RectF(72f, 900f, 330f, 1158f)
                canvas.drawBitmap(art, null, destination, Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true })
            }
        }
        paint.color = android.graphics.Color.WHITE; paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        paint.textSize = 58f; canvas.drawText("SOCIO RECAP", 72f, 130f, paint)
        paint.textSize = 42f; canvas.drawText("МОЯ МУЗЫКА • $period", 72f, 230f, paint)
        paint.textSize = 104f; canvas.drawText(formatMinutes(s.minutes), 72f, 430f, paint)
        paint.textSize = 38f; paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        canvas.drawText("${s.totalPlays} прослушиваний", 72f, 500f, paint)
        canvas.drawText("Артист №1: ${s.topArtist?.name ?: "—"}".take(35), 72f, 660f, paint)
        canvas.drawText("Трек №1: ${s.topTrack?.title ?: "—"}".take(35), 72f, 740f, paint)
        canvas.drawText("Жанр: ${s.genres.first()}".take(35), 72f, 820f, paint)
        paint.textSize = 28f; canvas.drawText("Моя музыкальная история — SocioMusic", 72f, 1250f, paint)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "socio-recap.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, "Мои музыкальные итоги в SocioMusic"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        context.startActivity(Intent.createChooser(intent, "Поделиться итогами"))
    }
}
