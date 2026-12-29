package com.example.sociomusic.data.remote

import com.example.sociomusic.data.AudioSource
import com.example.sociomusic.data.Track
import kotlinx.coroutines.*
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class MusicSource {
    private val cache = ConcurrentHashMap<String, Pair<AudioSource, Long>>()

    /** Ищет параллельно; ошибка одного источника не отменяет другой. */
    suspend fun search(query: String): List<Track> = coroutineScope {
        val results = listOf(
            async(Dispatchers.IO) { attempt { searchIn(ServiceList.YouTube, "music_songs", query, "YouTube Music") } },
            async(Dispatchers.IO) { attempt { searchIn(ServiceList.SoundCloud, "tracks", query, "SoundCloud") } }
        ).awaitAll()
        if (results.all { it.isFailure }) throw results.first().exceptionOrNull()!!
        val lists = results.map { it.getOrDefault(emptyList()) }
        // чередуем источники, чтобы оба были видны в начале выдачи
        (0 until (lists.maxOfOrNull { it.size } ?: 0))
            .flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
            .distinctBy { it.id }
    }

    private inline fun <T> attempt(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun searchIn(service: StreamingService, filter: String, query: String, label: String): List<Track> {
        val extractor = service.getSearchExtractor(query, listOf(filter), "")
        extractor.fetchPage()
        return extractor.initialPage.items.filterIsInstance<StreamInfoItem>().map { item ->
            Track(
                id = item.url,
                title = item.name,
                artist = item.uploaderName.orEmpty().removeSuffix(" - Topic"),
                durationSec = item.duration.coerceAtLeast(0),
                artworkUrl = item.thumbnails.maxByOrNull { it.height }?.url,
                source = label
            )
        }
    }

    /** Блокирующий вызов: только из фонового потока (его же использует плеер). */
    fun resolveBlocking(trackId: String): AudioSource {
        cache[trackId]?.let { (source, time) ->
            if (System.currentTimeMillis() - time < 30 * 60_000) return source
        }
        val streams = StreamInfo.getInfo(trackId).audioStreams.filter { it.isUrl }
        val progressive = streams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .maxByOrNull { it.averageBitrate }
        // Opus внутри HLS ExoPlayer не играет
        val best = progressive ?: streams
            .filter { it.deliveryMethod == DeliveryMethod.HLS && it.format != MediaFormat.OPUS }
            .maxByOrNull { it.averageBitrate }
            ?: throw IOException("Нет доступного аудиопотока")
        val result = AudioSource(best.content, best.deliveryMethod == DeliveryMethod.HLS)
        cache[trackId] = result to System.currentTimeMillis()
        return result
    }

    /** Вызывать при ошибке 403, чтобы получить свежую ссылку. */
    fun invalidate(trackId: String) { cache.remove(trackId) }
}
