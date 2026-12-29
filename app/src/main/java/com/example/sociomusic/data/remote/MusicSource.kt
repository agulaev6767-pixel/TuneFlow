package com.example.sociomusic.data.remote

import com.example.sociomusic.data.AudioSource
import com.example.sociomusic.data.AudioQuality
import com.example.sociomusic.data.Track
import com.example.sociomusic.data.WaveSource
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
    suspend fun search(query: String, sourceMode: WaveSource = WaveSource.ALL): List<Track> = coroutineScope {
        val tasks = when (sourceMode) {
            WaveSource.ALL -> listOf(
                async(Dispatchers.IO) { attempt { searchIn(ServiceList.YouTube, "music_songs", query, "YouTube Music") } },
                async(Dispatchers.IO) { attempt { searchIn(ServiceList.SoundCloud, "tracks", query, "SoundCloud") } }
            )
            WaveSource.SOUNDCLOUD -> listOf(async(Dispatchers.IO) { attempt { searchIn(ServiceList.SoundCloud, "tracks", query, "SoundCloud") } })
            WaveSource.OFFICIAL -> listOf(async(Dispatchers.IO) { attempt { searchIn(ServiceList.YouTube, "music_songs", "$query official audio", "YouTube Music") } })
        }
        val results = tasks.awaitAll()
        if (results.all { it.isFailure }) throw results.first().exceptionOrNull()!!
        val lists = results.map { it.getOrDefault(emptyList()) }
        // чередуем источники, чтобы оба были видны в начале выдачи
        (0 until (lists.maxOfOrNull { it.size } ?: 0))
            .flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
            .distinctBy { it.id }
            .let { tracks -> if (sourceMode == WaveSource.OFFICIAL) tracks.filter { it.source == "YouTube Music" } else tracks }
    }

    /** Извлекает все доступные элементы YouTube или SoundCloud-плейлиста через NewPipeExtractor. */
    suspend fun importPlaylist(url: String): Pair<String, List<Track>> = withContext(Dispatchers.IO) {
        var input = url.trim()
        if (input.contains("soundcloud.com")) {
            val conn = java.net.URL(input).openConnection() as java.net.HttpURLConnection
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            conn.connect()
            input = conn.url.toString()
            conn.disconnect()
        }
        input = input.replace("https://soundcloud.com", "https://soundcloud.com/").substringBefore("?")
        val service = when {
            input.startsWith("https://soundcloud.com/") || input.startsWith("http://soundcloud.com/") -> ServiceList.SoundCloud
            input.startsWith("https://www.youtube.com/playlist") || input.startsWith("https://music.youtube.com/playlist") ||
                input.startsWith("https://youtube.com/playlist") || input.startsWith("https://m.youtube.com/playlist") -> ServiceList.YouTube
            else -> throw IllegalArgumentException("Поддерживаются ссылки на YouTube Music и SoundCloud")
        }
        val normalized = if (service == ServiceList.YouTube) input
            .replace("https://music.youtube.com/playlist", "https://www.youtube.com/playlist")
            .replace("https://m.youtube.com/playlist", "https://www.youtube.com/playlist") else input
        val extractor = service.getPlaylistExtractor(normalized)
        extractor.fetchPage()
        val title = runCatching { extractor.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Импортированный плейлист"
        val collected = LinkedHashMap<String, Track>()
        var page = extractor.initialPage
        var pages = 0
        while (true) {
            page.items.filterIsInstance<StreamInfoItem>().forEach { item ->
                val track = Track(
                    id = item.url,
                    title = item.name,
                    artist = item.uploaderName.orEmpty().removeSuffix(" - Topic"),
                    durationSec = item.duration.coerceAtLeast(0),
                    artworkUrl = highResolutionArtwork(item.url, item.thumbnails.maxByOrNull { it.height }?.url),
                    source = if (service == ServiceList.SoundCloud) "SoundCloud" else "YouTube Music"
                )
                collected.putIfAbsent(track.id, track)
            }
            if (!page.hasNextPage() || ++pages >= 40) break
            val nextPage = page.nextPage ?: break
            page = extractor.getPage(nextPage)
        }
        title to collected.values.toList()
    }

    suspend fun importYoutubePlaylist(url: String): Pair<String, List<Track>> = importPlaylist(url)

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
                artworkUrl = highResolutionArtwork(item.url, item.thumbnails.maxByOrNull { it.height }?.url),
                source = label
            )
        }
    }


    private fun highResolutionArtwork(pageUrl: String, fallback: String?): String? {
        val id = Regex("""(?:v=|youtu\.be/|shorts/)([A-Za-z0-9_-]{11})""")
            .find(pageUrl)?.groupValues?.getOrNull(1)
        return if (id != null) "https://i.ytimg.com/vi/$id/maxresdefault.jpg" else fallback
    }

    /** Блокирующий вызов: только из фонового потока (его же использует плеер). */
    fun resolveBlocking(trackId: String, quality: AudioQuality = AudioQuality.AUTO): AudioSource {
        val cacheKey = "$trackId:${quality.name}"
        cache[cacheKey]?.let { (source, time) ->
            if (System.currentTimeMillis() - time < 30 * 60_000) return source
        }
        val streams = StreamInfo.getInfo(trackId).audioStreams.filter { it.isUrl }
        val progressiveStreams = streams.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
        val progressive = when (quality) {
            AudioQuality.HIGH -> progressiveStreams.maxByOrNull { it.averageBitrate }
            AudioQuality.STANDARD -> progressiveStreams.minByOrNull { kotlin.math.abs(it.averageBitrate - 128_000) }
            AudioQuality.AUTO -> progressiveStreams.maxByOrNull { it.averageBitrate }
        }
        // Opus внутри HLS ExoPlayer не играет
        val hlsStreams = streams.filter { it.deliveryMethod == DeliveryMethod.HLS && it.format != MediaFormat.OPUS }
        val best = progressive ?: when (quality) {
            AudioQuality.STANDARD -> hlsStreams.minByOrNull { kotlin.math.abs(it.averageBitrate - 128_000) }
            else -> hlsStreams.maxByOrNull { it.averageBitrate }
        }
            ?: throw IOException("Нет доступного аудиопотока")
        val result = AudioSource(best.content, best.deliveryMethod == DeliveryMethod.HLS)
        cache[cacheKey] = result to System.currentTimeMillis()
        return result
    }

    /** Вызывать при ошибке 403, чтобы получить свежую ссылку. */
    fun invalidate(trackId: String) { cache.keys.removeAll { it.startsWith("$trackId:") } }
}
