package com.example.sociomusic.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.media3.common.Player
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.example.sociomusic.App
import com.example.sociomusic.data.Lyrics
import com.example.sociomusic.data.Track
import com.example.sociomusic.playback.toTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class WidgetData(
    val title: String = "SocioMusic", val artist: String = "Включите трек",
    val art: Bitmap? = null, val background: Bitmap? = null,
    val playing: Boolean = false, val liked: Boolean = false, val text: String = "",
    val previousLine: String = "", val activeLine: String = "", val nextLine: String = "", val nextLine2: String = ""
)

object WidgetHub {
    val data = MutableStateFlow(WidgetData())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun update(context: Context, change: (WidgetData) -> WidgetData) {
        val old = data.value
        data.update(change)
        if (data.value == old) return
        scope.launch {
            CompactWidget().updateAll(context)
            CardWidget().updateAll(context)
            LyricsWidget().updateAll(context)
        }
    }
}

/** Живёт вместе с PlaybackService; все обращения к плееру на главном потоке. */
@OptIn(ExperimentalCoroutinesApi::class)
class WidgetUpdater(private val app: App, private val player: Player, parent: CoroutineScope) : Player.Listener {
    private val scope = CoroutineScope(parent.coroutineContext + Job(parent.coroutineContext[Job]))
    private val track = MutableStateFlow<Track?>(null)
    private val playing = MutableStateFlow(false)
    private val screenOn = MutableStateFlow(app.getSystemService(PowerManager::class.java).isInteractive)
    private var lyrics: Lyrics? = null
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            screenOn.value = intent.action == Intent.ACTION_SCREEN_ON
        }
    }

    init {
        player.addListener(this)
        ContextCompat.registerReceiver(app, screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)

        val current = track.filterNotNull().distinctUntilChangedBy { it.id }
        scope.launch {
            current.flatMapLatest { app.repository.isFavorite(it.id) }
                .collect { liked -> WidgetHub.update(app) { it.copy(liked = liked) } }
        }
        scope.launch {
            current.collectLatest { t ->
                WidgetHub.update(app) { it.copy(title = t.title, artist = t.artist, art = null, background = null, previousLine = "", activeLine = "", nextLine = "", nextLine2 = "") }
                val art = loadArtwork(t)
                val blur = art?.let { makeSoftBlur(it) }
                WidgetHub.update(app) { it.copy(art = art, background = blur) }
            }
        }
        scope.launch {
            combine(current, app.repository.lyricsVersion) { t, _ -> t }.transformLatest { t ->
                emit(Pair<Lyrics?, Boolean>(null, true))
                emit(Pair(runCatching { app.repository.lyrics(t) }.getOrNull(), false))
            }.combine(playing) { l, p -> l to p }
                .combine(screenOn) { (l, p), on -> Triple(l, p, on) }
                .collectLatest { (result, isPlaying, on) ->
                    lyrics = result.first
                    showText(result.second)
                    while (isPlaying && on && !lyrics?.synced.isNullOrEmpty() &&
                        GlanceAppWidgetManager(app).getGlanceIds(LyricsWidget::class.java).isNotEmpty()
                    ) {
                        delay(500)
                        showText(false)
                    }
                }
        }
        refresh()
    }

    private fun showText(loading: Boolean) {
        val synced = lyrics?.synced.orEmpty()
        if (synced.isNotEmpty()) {
            val i = synced.indexOfLast { it.timeMs <= player.currentPosition }
            val previous = synced.getOrNull(i - 1)?.text.orEmpty()
            val active = synced.getOrNull(i)?.text ?: "♪"
            val next = synced.getOrNull(i + 1)?.text.orEmpty()
            val next2 = synced.getOrNull(i + 2)?.text.orEmpty()
            WidgetHub.update(app) {
                it.copy(text = active, previousLine = previous, activeLine = active, nextLine = next, nextLine2 = next2)
            }
            return
        }
        val fallback = when {
            loading -> "Ищем текст…"
            else -> lyrics?.plain?.lines()?.filter { it.isNotBlank() }?.take(3)?.joinToString("\n")
                ?: "Текст не найден"
        }
        WidgetHub.update(app) { it.copy(text = fallback, previousLine = "", activeLine = fallback, nextLine = "", nextLine2 = "") }
    }

    private suspend fun loadArtwork(track: Track): Bitmap? = withContext(Dispatchers.IO) {
        val videoId = Regex("""(?:v=|youtu\.be/|shorts/)([A-Za-z0-9_-]{11})""")
            .find(track.id)?.groupValues?.getOrNull(1)
        val candidates = buildList {
            if (videoId != null) {
                add("https://i.ytimg.com/vi/$videoId/maxresdefault.jpg")
                add("https://i.ytimg.com/vi/$videoId/hqdefault.jpg")
            }
            track.artworkUrl?.let { add(it) }
        }.distinct()
        for (url in candidates) {
            val request = ImageRequest.Builder(app).data(url).size(1200).allowHardware(false).build()
            val bitmap = (SingletonImageLoader.get(app).execute(request) as? SuccessResult)
                ?.image?.toBitmap()
            if (bitmap != null && bitmap.width >= 300 && bitmap.height >= 160) return@withContext bitmap
        }
        null
    }

    /** Мягкое размытие из полноценной обложки, а не растянутая пиксельная миниатюра. */
    private fun makeSoftBlur(source: Bitmap): Bitmap {
        val w = 96
        val h = (source.height * w.toFloat() / source.width).toInt().coerceIn(48, 96)
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        var pass = pixels
        repeat(4) {
            val out = pass.copyOf()
            for (y in 1 until h - 1) for (x in 1 until w - 1) {
                var aa = 0; var rr = 0; var gg = 0; var bb = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val c = pass[(y + dy) * w + x + dx]
                    aa += (c ushr 24) and 255; rr += (c ushr 16) and 255
                    gg += (c ushr 8) and 255; bb += c and 255
                }
                out[y * w + x] = android.graphics.Color.argb(aa / 9, rr / 9, gg / 9, bb / 9)
            }
            pass = out
        }
        return Bitmap.createBitmap(pass, w, h, Bitmap.Config.ARGB_8888)
    }

    override fun onEvents(player: Player, events: Player.Events) = refresh()

    private fun refresh() {
        track.value = player.currentMediaItem?.toTrack()
        playing.value = player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE
        WidgetHub.update(app) { it.copy(playing = playing.value) }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int
    ) {
        if (!lyrics?.synced.isNullOrEmpty()) showText(false)
    }

    fun release() {
        player.removeListener(this)
        app.unregisterReceiver(screen)
        scope.cancel()
        WidgetHub.update(app) { it.copy(playing = false) }
    }
}
