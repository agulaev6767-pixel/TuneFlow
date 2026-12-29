package com.example.sociomusic.playback

import android.app.PendingIntent
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.common.PlaybackParameters
import android.media.audiofx.Equalizer
import android.media.audiofx.BassBoost
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.sociomusic.App
import com.example.sociomusic.data.remote.USER_AGENT
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.*
import java.util.concurrent.Executors
import com.example.sociomusic.data.local.ListenEventEntity

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val executor = Executors.newFixedThreadPool(2)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var widgets: com.example.sociomusic.widget.WidgetUpdater? = null
    private var retriedId: String? = null
    private var failures = 0

    override fun onCreate() {
        super.onCreate()
        val app = application as App
        val data = DefaultDataSource.Factory(
            this, OkHttpDataSource.Factory(app.http).setUserAgent(USER_AGENT)
        )
        val cacheFactory = CacheDataSource.Factory().setCache(app.audioCache).setUpstreamDataSourceFactory(data).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val sources = LazyMediaSourceFactory(DefaultMediaSourceFactory(cacheFactory), app.musicSource, executor, { app.repository.settings.settings.value.audioQuality }, { app.repository.downloadedStreamBlocking(it) })
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(sources)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true // аудиофокус: пауза при звонке
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        PlaybackAudioEffects.attach(player)
        var listenedTrackId: String? = null
        var listenedTrack: com.example.sociomusic.data.Track? = null
        var lastPositionMs = 0L
        var listenedMs = 0L
        var listenEventId: Long? = null
        var lastPersistedMs = 0L
        var sessionTimestamp = System.currentTimeMillis()
        var sessionHour = java.time.Instant.ofEpochMilli(sessionTimestamp).atZone(java.time.ZoneId.systemDefault()).hour
        fun eventSnapshot(id: Long) = listenedTrack?.let { track ->
            ListenEventEntity(id, track.id, track.title, track.artist, track.artworkUrl, track.source, listenedMs, sessionTimestamp, sessionHour)
        }
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val previous = listenEventId?.let(::eventSnapshot)
                if (previous != null) scope.launch { app.repository.updateListenEvent(previous) }
                val track = mediaItem?.toTrack() ?: return
                listenedTrack = track
                listenedTrackId = track.id
                lastPositionMs = player.currentPosition.coerceAtLeast(0L)
                listenedMs = 0L
                listenEventId = null
                lastPersistedMs = 0L
                sessionTimestamp = System.currentTimeMillis()
                sessionHour = java.time.Instant.ofEpochMilli(sessionTimestamp).atZone(java.time.ZoneId.systemDefault()).hour
                scope.launch { app.repository.addToHistory(track) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    PlaybackAudioEffects.refresh()
                    failures = 0
                    retriedId = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val item = player.currentMediaItem ?: return
                if (retriedId != item.mediaId) {
                    // ссылка могла протухнуть: берём новую и пробуем один раз
                    retriedId = item.mediaId
                    app.musicSource.invalidate(item.mediaId)
                    val index = player.currentMediaItemIndex
                    val position = player.currentPosition
                    player.replaceMediaItem(index, item)
                    player.seekTo(index, position)
                    player.prepare()
                } else if (++failures < 3 && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                }
            }
        })

        val builder = MediaSession.Builder(this, player).setCallback(object : MediaSession.Callback {
            // URI не всегда переживает передачу от контроллера, восстанавливаем из mediaId
            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>
            ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                mediaItems.map { it.buildUpon().setUri(it.mediaId).build() }.toMutableList()
            )
        })
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setSessionActivity(PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE))
        }
        session = builder.build()
        widgets = com.example.sociomusic.widget.WidgetUpdater(app, player, scope)
        scope.launch {
            while (isActive) {
                delay(1_000)
                if (!player.isPlaying) {
                    lastPositionMs = player.currentPosition.coerceAtLeast(0L)
                    continue
                }
                val item = player.currentMediaItem ?: continue
                val track = item.toTrack() ?: continue
                if (listenedTrackId != track.id) {
                    val previous = listenEventId?.let(::eventSnapshot)
                    if (previous != null) app.repository.updateListenEvent(previous)
                    listenedTrack = track
                    listenedTrackId = track.id
                    lastPositionMs = player.currentPosition.coerceAtLeast(0L)
                    listenedMs = 0L
                    listenEventId = null
                    lastPersistedMs = 0L
                    sessionTimestamp = System.currentTimeMillis()
                    sessionHour = java.time.Instant.ofEpochMilli(sessionTimestamp).atZone(java.time.ZoneId.systemDefault()).hour
                    continue
                }
                val position = player.currentPosition.coerceAtLeast(0L)
                val delta = (position - lastPositionMs).coerceIn(0L, 1_500L)
                lastPositionMs = position
                listenedMs += delta
                if (listenedMs >= 15_000L && (listenEventId == null || listenedMs - lastPersistedMs >= 5_000L)) {
                    val current = ListenEventEntity(
                        id = listenEventId ?: 0L,
                        trackId = track.id,
                        title = track.title,
                        artist = track.artist,
                        artUrl = track.artworkUrl,
                        source = track.source,
                        durationPlayedMs = listenedMs,
                        timestamp = sessionTimestamp,
                        hourOfDay = sessionHour
                    )
                    if (listenEventId == null) listenEventId = app.repository.recordListenEvent(current)
                    else app.repository.updateListenEvent(current)
                    lastPersistedMs = listenedMs
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        PlaybackAudioEffects.detach()
        widgets?.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        scope.cancel()
        executor.shutdown()
        super.onDestroy()
    }
}

/** Audio effects are owned by the playback service, so they survive screen changes. */
object PlaybackAudioEffects {
    @Volatile private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var sleepJob: kotlinx.coroutines.Job? = null
    private val timerScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
    val sleepRemainingMs = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)
    fun attach(value: ExoPlayer) { player = value; recreate() }
    fun detach() { sleepJob?.cancel(); sleepJob = null; sleepRemainingMs.value = null; equalizer?.release(); bass?.release(); equalizer = null; bass = null; player = null }
    fun refresh() = recreate()
    fun sessionId(): Int = player?.audioSessionId?.takeIf { it != 0 } ?: error("no session")
    private fun recreate() {
        val p = player ?: return
        runCatching { equalizer?.release(); equalizer = Equalizer(0, p.audioSessionId).apply { enabled = true } }
        runCatching { bass?.release(); bass = BassBoost(0, p.audioSessionId).apply { enabled = true } }
    }
    fun setBass(percent: Int) { runCatching { bass?.setStrength((percent.coerceIn(0,100) * 10).toShort()) } }
    fun setBand(band: Short, level: Int) { runCatching { val e = equalizer ?: return; val count = e.numberOfBands.toInt(); if (count <= 0) return; val target = (band.toInt().coerceIn(0,4) * (count - 1) / 4).toShort(); val range = e.bandLevelRange; e.setBandLevel(target, (range[0] + (range[1]-range[0]) * level.coerceIn(-100,100) / 100).toShort()) } }
    fun setSpeed(speed: Float) { player?.playbackParameters = PlaybackParameters(speed.coerceIn(.8f,1.25f), speed.coerceIn(.8f,1.25f)) }
    fun setVolume(volume: Float) { player?.volume = volume.coerceIn(0f,1f) }
    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel(); val p = player ?: return
        sleepJob = timerScope.launch {
            val waitMs = if (minutes == -1) (p.duration - p.currentPosition).coerceAtLeast(0L) else minutes.coerceAtLeast(1) * 60_000L
            val endAt = android.os.SystemClock.elapsedRealtime() + waitMs
            while (android.os.SystemClock.elapsedRealtime() < endAt - 15_000L) { sleepRemainingMs.value = endAt - android.os.SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(1_000) }
            val initial = p.volume
            repeat(15) { step -> sleepRemainingMs.value = (endAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L); p.volume = initial * (1f - (step + 1) / 15f); kotlinx.coroutines.delay(1_000) }
            p.pause(); p.volume = initial; sleepRemainingMs.value = null
        }
    }
    fun cancelSleepTimer() { sleepJob?.cancel(); sleepJob = null; player?.volume = 1f; sleepRemainingMs.value = null }
}
