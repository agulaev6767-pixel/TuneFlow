package com.example.sociomusic.playback

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.CompositeMediaSource
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.Allocator
import com.example.sociomusic.data.remote.MusicSource
import com.example.sociomusic.data.AudioQuality
import java.io.IOException
import java.util.concurrent.ExecutorService

/** Получает ссылку в фоне и только потом выбирает тип источника: HLS или обычный файл. */
@OptIn(UnstableApi::class)
class LazyMediaSource(
    private val item: MediaItem,
    private val music: MusicSource,
    private val factory: MediaSource.Factory,
    private val executor: ExecutorService,
    private val quality: () -> AudioQuality,
    private val offlineUrl: (String) -> String?
) : CompositeMediaSource<Int>() {
    private var child: MediaSource? = null
    private var error: IOException? = null
    private var generation = 0

    override fun getMediaItem() = item

    override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
        super.prepareSourceInternal(mediaTransferListener)
        error = null
        val current = ++generation
        val handler = Util.createHandlerForCurrentLooper()
        executor.execute {
            val result = runCatching { offlineUrl(item.mediaId)?.let { com.example.sociomusic.data.AudioSource(it, false) } ?: music.resolveBlocking(item.mediaId, quality()) }
            handler.post {
                if (current != generation) return@post // источник уже освобождён
                result.onSuccess { audio ->
                    val resolved = item.buildUpon()
                        .setUri(audio.url)
                        .setCustomCacheKey(if (audio.url.startsWith("file:")) audio.url else item.mediaId)
                        .setMimeType(if (audio.isHls) MimeTypes.APPLICATION_M3U8 else null)
                        .build()
                    val source = factory.createMediaSource(resolved)
                    child = source
                    prepareChildSource(0, source)
                }.onFailure { error = IOException("Не удалось получить поток: ${it.message}", it) }
            }
        }
    }

    override fun maybeThrowSourceInfoRefreshError() {
        error?.let { throw it }
        super.maybeThrowSourceInfoRefreshError()
    }

    override fun onChildSourceInfoRefreshed(childSourceId: Int, mediaSource: MediaSource, newTimeline: Timeline) =
        refreshSourceInfo(newTimeline)

    override fun createPeriod(id: MediaSource.MediaPeriodId, allocator: Allocator, startPositionUs: Long): MediaPeriod =
        child!!.createPeriod(id, allocator, startPositionUs)

    override fun releasePeriod(mediaPeriod: MediaPeriod) {
        child?.releasePeriod(mediaPeriod)
    }

    override fun releaseSourceInternal() {
        generation++
        super.releaseSourceInternal()
        child = null
    }
}

@OptIn(UnstableApi::class)
class LazyMediaSourceFactory(
    private val delegate: MediaSource.Factory,
    private val music: MusicSource,
    private val executor: ExecutorService,
    private val quality: () -> AudioQuality,
    private val offlineUrl: (String) -> String?
) : MediaSource.Factory by delegate {
    override fun createMediaSource(mediaItem: MediaItem): MediaSource =
        LazyMediaSource(mediaItem, music, delegate, executor, quality, offlineUrl)
}
