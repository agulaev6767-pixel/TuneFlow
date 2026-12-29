package com.example.sociomusic.data.remote

import com.example.sociomusic.data.LyricLine
import com.example.sociomusic.data.Lyrics
import com.example.sociomusic.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.math.abs

data class SongQuery(val artist: String, val title: String)

object QuerySanitizer {
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val brackets = rx("""\([^)]*\)|\[[^\]]*]|\{[^}]*\}|【[^】]*】""")
    private val tail = rx("""\b(prod\b|feat\b|ft\.).*$|\|.*$""")
    private val junk = rx("""\b(official|audio|video|lyrics?|remaster(ed)?|bass\s*boost(ed)?|slowed|reverb(ed)?|sped\s*up|clip|cover|\d+\s*kbps)\b""")
    private val dash = rx("""\s+-\s+|\s*[–—]\s*""")

    fun clean(text: String) = text.replace(brackets, " ").replace(tail, " ").replace(junk, " ")
        .replace(rx("""\s+"""), " ").trim(' ', '-', '+', '&', ',', '.', '_', '/', '"')

    /** Сначала делим по тире, потом чистим: иначе «A feat. B - Song» потеряет название. */
    fun parse(track: Track): SongQuery {
        val parts = track.title.replace(brackets, " ").split(dash).map(::clean).filter { it.isNotEmpty() }
        return if (parts.size >= 2) SongQuery(parts[0], parts[1])
        else SongQuery(clean(track.artist), parts.firstOrNull() ?: track.title)
    }
}

data class LyricsCandidate(val title: String, val artist: String, val durationSec: Long, val json: String) {
    val synced get() = !JSONObject(json).isNull("syncedLyrics")
}

class LrcLibApi(private val client: OkHttpClient) {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    /** Возвращает JSON найденной записи или null. */
    suspend fun find(track: Track): String? = withContext(Dispatchers.IO) {
        val q = QuerySanitizer.parse(track)
        val exact = request("get", "artist_name" to q.artist, "track_name" to q.title)?.let(::JSONObject)
        if (exact != null && hasText(exact) && sameLength(exact, track)) return@withContext exact.toString()

        val best = search(q.title)
            .filter { hasText(it) && similarity(q.title, it.optString("trackName")) >= 0.6 }
            .maxByOrNull {
                similarity(q.title, it.optString("trackName")) * 3 +
                    similarity(q.artist, it.optString("artistName")) * 4 +
                    (if (sameLength(it, track)) 2 else 0) +
                    (if (!it.isNull("syncedLyrics")) 1 else 0)
            } ?: exact?.takeIf(::hasText) ?: return@withContext null
        // другая версия (slowed, ремикс): тайминги не совпадут, оставляем обычный текст
        if (!sameLength(best, track) && !best.isNull("plainLyrics")) best.put("syncedLyrics", JSONObject.NULL)
        best.toString()
    }

    suspend fun manual(query: String): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        search(query).filter(::hasText).map {
            LyricsCandidate(it.optString("trackName"), it.optString("artistName"), it.optLong("duration"), it.toString())
        }
    }

    fun parse(json: String): Lyrics {
        val o = JSONObject(json)
        fun text(key: String) = if (o.isNull(key)) null else o.optString(key).ifBlank { null }
        return Lyrics(parseLrc(text("syncedLyrics").orEmpty()), text("plainLyrics"), o.optBoolean("instrumental"))
    }

    private fun hasText(o: JSONObject) =
        !o.isNull("syncedLyrics") || !o.isNull("plainLyrics") || o.optBoolean("instrumental")

    private fun sameLength(o: JSONObject, t: Track) =
        t.durationSec <= 0 || abs(o.optDouble("duration") - t.durationSec) <= 4

    private fun words(s: String) = s.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }.toSet()

    private fun similarity(a: String, b: String): Double {
        val x = words(a)
        val y = words(b)
        return if (x.isEmpty() || y.isEmpty()) 0.0 else x.intersect(y).size.toDouble() / x.union(y).size
    }

    private fun search(query: String): List<JSONObject> {
        val array = JSONArray(request("search", "q" to query) ?: return emptyList())
        return List(array.length()) { array.getJSONObject(it) }
    }

    private fun request(path: String, vararg params: Pair<String, String>): String? {
        val url = "https://lrclib.net/api/$path".toHttpUrl().newBuilder()
        params.forEach { url.addQueryParameter(it.first, it.second) }
        val request = Request.Builder().url(url.build()).header("User-Agent", "SocioMusic/1.1 (personal app)").build()
        client.newCall(request).execute().use { r ->
            // /get отвечает 404 (или 400), если точного совпадения нет
            if (path == "get" && (r.code == 404 || r.code == 400)) return null
            if (!r.isSuccessful) throw IOException("LRCLIB: HTTP ${r.code}")
            return r.body.string()
        }
    }

    private fun parseLrc(lrc: String): List<LyricLine> = lrc.lineSequence().flatMap { line ->
        val text = line.replace(timeTag, "").trim()
        timeTag.findAll(line).map { tag ->
            val (min, sec, fraction) = tag.destructured
            LyricLine(min.toLong() * 60_000 + sec.toLong() * 1000 + fraction.padEnd(3, '0').toLong(), text)
        }
    }.sortedBy { it.timeMs }.toList()
}
