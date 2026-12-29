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

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val track = mediaItem?.toTrack() ?: return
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
