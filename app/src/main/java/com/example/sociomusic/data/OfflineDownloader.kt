package com.example.sociomusic.data

import com.example.sociomusic.data.remote.USER_AGENT
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request

class OfflineDownloader(private val http: OkHttpClient) {
    private fun request(url: String) = Request.Builder().url(url).header("User-Agent", USER_AGENT)

    suspend fun save(audio: AudioSource, target: File, onProgress: (Float) -> Unit) {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        try {
            part.outputStream().use { out -> if (audio.isHls) hls(audio.url, out, onProgress) else direct(audio.url, out, onProgress) }
            if (part.length() == 0L) throw IOException("Получен пустой файл")
            if (!part.renameTo(target)) throw IOException("Не удалось сохранить файл")
        } finally {
            part.delete()
        }
    }

    /** Кусками по 1 МБ: так YouTube не режет скорость. */
    private suspend fun direct(url: String, out: OutputStream, onProgress: (Float) -> Unit) {
        var from = 0L
        var total = Long.MAX_VALUE
        while (from < total) {
            coroutineContext.ensureActive()
            http.newCall(request(url).header("Range", "bytes=$from-${from + 1_048_575}").build()).execute().use { r ->
                if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                val written = r.body.byteStream().copyTo(out)
                if (r.code == 200) total = written
                else total = r.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: throw IOException("Неизвестный размер файла")
                if (written == 0L) throw IOException("Загрузка оборвалась")
                from += written
            }
            onProgress((from.toFloat() / total).coerceAtMost(.99f))
        }
    }

    private suspend fun hls(url: String, out: OutputStream, onProgress: (Float) -> Unit) {
        var base = url
        var lines = text(base)
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            // мастер-плейлист: берём вариант с наибольшим битрейтом
            val best = lines.indices.filter { lines[it].startsWith("#EXT-X-STREAM-INF") }
                .maxBy { Regex("BANDWIDTH=(\\d+)").find(lines[it])?.groupValues?.get(1)?.toLong() ?: 0L }
            base = resolve(base, lines[best + 1])
            lines = text(base)
        }
        if (lines.any { (it.startsWith("#EXT-X-KEY") && "METHOD=NONE" !in it) || it.startsWith("#EXT-X-BYTERANGE") })
            throw IOException("Поток защищён или не поддерживается")
        // init-сегмент (fMP4) должен идти первым
        val init = lines.firstOrNull { it.startsWith("#EXT-X-MAP") }?.substringAfter("URI=\"")?.substringBefore('"')
        val parts = listOfNotNull(init) + lines.filter { !it.startsWith("#") }
        parts.forEachIndexed { i, segment ->
            coroutineContext.ensureActive()
            http.newCall(request(resolve(base, segment)).build()).execute().use { r ->
                if (!r.isSuccessful) throw IOException("Сегмент ${i + 1}: HTTP ${r.code}")
                r.body.byteStream().copyTo(out)
            }
            onProgress((i + 1f) / parts.size * .99f)
        }
    }

    private fun text(url: String) = http.newCall(request(url).build()).execute().use { r ->
        if (!r.isSuccessful) throw IOException("Плейлист: HTTP ${r.code}")
        r.body.string().lines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun resolve(base: String, path: String) = java.net.URI(base).resolve(path).toString()
}
