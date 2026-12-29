package com.example.sociomusic.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.sociomusic.data.Track
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerState(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val error: String? = null,
    val remaining: Int = 0,
    val queue: List<Track> = emptyList()
)

/** Мост между UI и сервисом. Создаётся в ViewModel, все вызовы на главном потоке. */
class PlayerConnection(context: Context) {
    private val _state = MutableStateFlow(PlayerState())
    val state = _state.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private var pending: ((MediaController) -> Unit)? = null
    private val future = MediaController.Builder(
        context, SessionToken(context, ComponentName(context, PlaybackService::class.java))
    ).buildAsync()

    init {
        future.addListener({
            if (future.isCancelled) return@addListener
            val c = runCatching { future.get() }.getOrElse {
                _state.value = PlayerState(error = "Плеер недоступен: ${it.message}")
                return@addListener
            }
            controller = c
            pending?.invoke(c)
            pending = null
            // опрос раз в 200 мс нужен для прогресс-бара и текста
            scope.launch {
                while (isActive) {
                    update(c)
                    delay(200)
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun update(c: MediaController) {
        val track = c.currentMediaItem?.toTrack()
        _state.value = PlayerState(
            track = track,
            isPlaying = c.playWhenReady && c.playbackState != Player.STATE_ENDED,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.takeIf { it != C.TIME_UNSET } ?: ((track?.durationSec ?: 0L) * 1000),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            error = c.playerError?.message,
            remaining = c.mediaItemCount - c.currentMediaItemIndex - 1,
            queue = (c.currentMediaItemIndex + 1 until c.mediaItemCount).mapNotNull { c.getMediaItemAt(it).toTrack() }
        )
    }

    private fun run(action: (MediaController) -> Unit) {
        val c = controller
        if (c == null) pending = action else { action(c); update(c) }
    }

    fun play(tracks: List<Track>, startIndex: Int) = run {
        it.setMediaItems(tracks.map { track -> track.toMediaItem() }, startIndex, 0)
        it.prepare()
        it.play()
    }

    fun append(tracks: List<Track>) = run { it.addMediaItems(tracks.map { t -> t.toMediaItem() }) }

    fun togglePlay() = run {
        if (it.playWhenReady && it.playbackState != Player.STATE_ENDED && it.playbackState != Player.STATE_IDLE) {
            it.pause()
        } else {
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            if (it.playbackState == Player.STATE_ENDED) it.seekToDefaultPosition()
            it.play()
        }
    }

    fun next() = run { it.seekToNext() }
    fun removeQueueItem(track: Track) = run { c -> val index = (c.currentMediaItemIndex + 1 until c.mediaItemCount).firstOrNull { c.getMediaItemAt(it).mediaId == track.id }; if (index != null) c.removeMediaItem(index) }
    fun setSpeed(speed: Float) = run { com.example.sociomusic.playback.PlaybackAudioEffects.setSpeed(speed) }
    fun setBass(percent: Int) = run { com.example.sociomusic.playback.PlaybackAudioEffects.setBass(percent) }
    fun setBand(band: Short, level: Int) = run { com.example.sociomusic.playback.PlaybackAudioEffects.setBand(band, level) }
    fun sleepTimer(minutes: Int) = run { com.example.sociomusic.playback.PlaybackAudioEffects.startSleepTimer(minutes) }
    fun cancelSleepTimer() = run { com.example.sociomusic.playback.PlaybackAudioEffects.cancelSleepTimer() }
    fun previous() = run { it.seekToPrevious() }
    fun seekTo(positionMs: Long) = run { it.seekTo(positionMs) }
    fun toggleShuffle() = run { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = run {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun release() {
        scope.cancel()
        MediaController.releaseFuture(future)
    }
}
