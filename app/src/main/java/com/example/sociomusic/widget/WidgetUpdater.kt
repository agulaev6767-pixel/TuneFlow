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
    val playing: Boolean = false, val liked: Boolean = false, val text: String = ""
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
                WidgetHub.update(app) { it.copy(title = t.title, artist = t.artist, art = null, background = null) }
                val request = ImageRequest.Builder(app).data(t.artworkUrl).size(240).allowHardware(false).build()
                val art = (SingletonImageLoader.get(app).execute(request) as? SuccessResult)?.image?.toBitmap()
                // крошечная копия при растягивании выглядит размытой
                val blur = art?.let { Bitmap.createScaledBitmap(it, 20, 20, true) }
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
                        delay(1200)
                        showText(false)
                    }
                }
        }
        refresh()
    }

    private fun showText(loading: Boolean) {
        val synced = lyrics?.synced.orEmpty()
        val text = when {
            loading -> "Ищем текст…"
            synced.isNotEmpty() -> {
                val i = synced.indexOfLast { it.timeMs <= player.currentPosition }
                listOf(synced.getOrNull(i)?.text ?: "♪", synced.getOrNull(i + 1)?.text.orEmpty()).joinToString("\n")
            }
            else -> lyrics?.plain?.lines()?.filter { it.isNotBlank() }?.take(5)?.joinToString("\n") ?: "Текст не найден"
        }
        WidgetHub.update(app) { it.copy(text = text) }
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
