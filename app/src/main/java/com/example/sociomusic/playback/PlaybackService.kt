package com.example.sociomusic.playback

import android.app.PendingIntent
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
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
        val sources = LazyMediaSourceFactory(DefaultMediaSourceFactory(data), app.musicSource, executor) { app.repository.settings.settings.value.audioQuality }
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
