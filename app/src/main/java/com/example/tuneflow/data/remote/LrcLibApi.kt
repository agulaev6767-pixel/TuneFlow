package com.example.tuneflow.data.remote

import com.example.tuneflow.data.LyricLine
import com.example.tuneflow.data.Lyrics
import com.example.tuneflow.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.math.abs

class LrcLibApi(private val client: OkHttpClient) {
    private val noise = Regex(
        """\s*[(\[][^)\]]*(official|video|audio|lyric|visuali[sz]er|клип)[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    suspend fun find(track: Track): Lyrics? = withContext(Dispatchers.IO) {
        val clean = track.title.replace(noise, "").trim()
        // у загрузок на SoundCloud название часто вида "Артист - Трек"
        val parts = clean.split(" - ", " – ", limit = 2)
        val artist = if (parts.size == 2) parts[0] else track.artist
        val title = if (parts.size == 2) parts[1] else clean

        val exact = search("track_name" to title, "artist_name" to artist)
        val found = exact.ifEmpty { search("q" to "$artist $title") }
        // другая длительность = другая версия (ремикс, sped up): тайминги не совпадут
        val match = found
            .filter { track.durationSec <= 0 || abs(it.optDouble("duration") - track.durationSec) <= 4 }
            .sortedBy { if (it.text("syncedLyrics") != null) 0 else 1 }
            .firstOrNull() ?: return@withContext null
        Lyrics(
            synced = parseLrc(match.text("syncedLyrics").orEmpty()),
            plain = match.text("plainLyrics"),
            instrumental = match.optBoolean("instrumental")
        )
    }

    private fun search(vararg params: Pair<String, String>): List<JSONObject> {
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
        params.forEach { url.addQueryParameter(it.first, it.second) }
        val request = Request.Builder().url(url.build())
            .header("User-Agent", "TuneFlow/1.0 (personal Android app)")
            .build()
        client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("LRCLIB: HTTP ${r.code}")
            val array = JSONArray(r.body.string())
            return List(array.length()) { array.getJSONObject(it) }
        }
    }

    private fun JSONObject.text(key: String): String? =
        if (isNull(key)) null else optString(key).ifBlank { null }

    private fun parseLrc(lrc: String): List<LyricLine> = lrc.lineSequence().flatMap { line ->
        val tags = timeTag.findAll(line).toList()
        val text = line.replace(timeTag, "").trim()
        tags.asSequence().map { tag ->
            val (min, sec, fraction) = tag.destructured
            val ms = fraction.padEnd(3, '0').toLong()
            LyricLine(min.toLong() * 60_000 + sec.toLong() * 1000 + ms, text)
        }
    }.sortedBy { it.timeMs }.toList()
}
