package com.example.sociomusic.data

import com.example.sociomusic.data.local.*
import com.example.sociomusic.data.remote.LrcLibApi
import com.example.sociomusic.data.remote.MusicSource
import com.example.sociomusic.data.WaveSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@OptIn(androidx.media3.common.util.UnstableApi::class)
class MusicRepository(
    private val source: MusicSource,
    private val lrcLib: LrcLibApi,
    private val dao: MusicDao,
    val settings: com.example.sociomusic.data.SettingsStore,
    private val audioCache: androidx.media3.datasource.cache.Cache,
    private val http: okhttp3.OkHttpClient,
    private val offlineDir: java.io.File
) {
    val downloaded = dao.downloadedTracks().asTracks()
    suspend fun download(track: Track, onProgress: (Float) -> Unit = {}) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        dao.upsertTrack(track.toEntity())
        val target = offlineFile(track.id)
        val downloader = OfflineDownloader(http)
        val primary = runCatching {
            val audio = source.resolveDownload(track, settings.settings.value.audioQuality)
            downloader.save(audio, target, onProgress)
        }
        if (primary.isFailure) {
            val cleanQuery = "${track.artist} - ${track.title}".replace(Regex("[☆\\[\\]()]"), " ").trim()
            val alt = source.search(cleanQuery, WaveSource.OFFICIAL).firstOrNull()
                ?: throw (primary.exceptionOrNull() ?: java.io.IOException("Не удалось скачать трек"))
            val altAudio = source.resolveDownload(alt, settings.settings.value.audioQuality)
            downloader.save(altAudio, target, onProgress)
        }
        dao.markDownloaded(DownloadedTrackEntity(track.id, System.currentTimeMillis(), android.net.Uri.fromFile(target).toString()))
        onProgress(1f)
    }
    private fun offlineFile(id: String) = java.io.File(offlineDir, java.security.MessageDigest.getInstance("SHA-256")
        .digest(id.toByteArray()).joinToString("") { "%02x".format(it) } + ".audio")
    fun downloadedStreamBlocking(trackId: String): String? = kotlinx.coroutines.runBlocking { dao.downloadedStream(trackId) }
    suspend fun removeDownload(trackId: String) { audioCache.removeResource(trackId); offlineFile(trackId).delete(); dao.removeDownloaded(trackId) }
    suspend fun repeatMix(): List<Track> = dao.repeatTracks(System.currentTimeMillis() - 14L*24*60*60*1000).map { it.toTrack() }
    suspend fun nightMix(): List<Track> = dao.nightTracks().map { it.toTrack() }

    suspend fun search(query: String, sourceMode: WaveSource = WaveSource.ALL): List<Track> {
        val local = dao.searchLocalTracks(query.trim()).map { it.toTrack() }
        val online = source.search(query.trim(), sourceMode)
        return (local + online).distinctBy { it.id }
    }

    suspend fun importYoutubePlaylist(url: String, requestedName: String? = null): Pair<String, Int> {
        val (extractedName, tracks) = source.importYoutubePlaylist(url)
        require(tracks.isNotEmpty()) { "В плейлисте не найдено доступных треков" }
        dao.savePlaylistWithTracks(requestedName?.takeIf { it.isNotBlank() } ?: extractedName, tracks.map { it.toEntity() })
        return extractedName to tracks.size
    }

    suspend fun importTextPlaylist(name: String, lines: List<String>, onProgress: (Int, Int) -> Unit = { _, _ -> }): Int {
        val playlistName = name.trim().ifBlank { "Импортированный плейлист" }
        val importedTracks = mutableListOf<Track>()
        lines.forEachIndexed { index, line ->
            val query = line.trim()
            if (query.isNotEmpty()) {
                val results = source.search(query, WaveSource.SOUNDCLOUD)
                val best = results.firstOrNull()
                if (best != null) importedTracks += best
            }
            onProgress(index + 1, lines.size)
        }
        val unique = importedTracks.distinctBy { it.id }
        if (unique.isNotEmpty()) dao.savePlaylistWithTracks(playlistName, unique.map { it.toEntity() })
        return unique.size
    }
    suspend fun translateToRussian(text: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val url = okhttp3.HttpUrl.Builder().scheme("https").host("translate.googleapis.com").addPathSegments("translate_a/single")
            .addQueryParameter("client", "gtx").addQueryParameter("sl", "auto").addQueryParameter("tl", "ru").addQueryParameter("dt", "t").addQueryParameter("q", text).build()
        val request = okhttp3.Request.Builder().url(url).get().build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Перевод недоступен (${response.code})")
            val root = org.json.JSONArray(response.body?.string().orEmpty())
            val chunks = root.optJSONArray(0) ?: org.json.JSONArray()
            buildString { for (i in 0 until chunks.length()) append(chunks.optJSONArray(i)?.optString(0).orEmpty()) }
        }
    }
    suspend fun lyrics(track: Track): Lyrics? =
        (settings.savedLyrics(track.id) ?: cache[track.id]
            ?: lrcLib.find(track)?.also { cache[track.id] = it })?.let(lrcLib::parse)
    suspend fun searchLyrics(query: String) = lrcLib.manual(query)
    fun chooseLyrics(trackId: String, json: String) {
        settings.saveLyrics(trackId, json)
        lyricsVersion.value++
    }
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()
    val lyricsVersion = kotlinx.coroutines.flow.MutableStateFlow(0)

    val favorites: Flow<List<Track>> = dao.favorites().asTracks()
    val recent: Flow<List<Track>> = dao.recent().asTracks()
    val playlists = dao.playlists()
    val playlistArtworks = dao.playlistArtworks()
    val historyCount = dao.historyCount()
    val favoriteCount = dao.favoriteCount()
    val playlistCount = dao.playlistCount()

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun recordListenEvent(event: ListenEventEntity): Long = dao.insertListenEvent(event)
    suspend fun updateListenEvent(event: ListenEventEntity) = dao.updateListenEvent(event)
    suspend fun listenEventsBetween(from: Long, until: Long) = dao.listenEventsBetween(from, until)

    suspend fun exportBackup(): String {
        val root = org.json.JSONObject()
        root.put("version", 1)
        val prefs = settings.settings.value
        root.put("settings", org.json.JSONObject().apply {
            put("playerStyle", prefs.playerStyle.name); put("slider", prefs.slider.name); put("theme", prefs.theme.name)
            put("coverFilter", prefs.coverFilter.name); put("accentFromCover", prefs.accentFromCover)
            put("centeredTitle", prefs.centeredTitle); put("glassOpacity", prefs.glassOpacity); put("glassBlur", prefs.glassBlur)
            put("searchPriority", prefs.searchPriority.name); put("audioQuality", prefs.audioQuality.name); put("autoLyrics", prefs.autoLyrics)
        })
        root.put("tracks", org.json.JSONArray().apply { dao.allTracks().forEach { t -> put(org.json.JSONObject().apply {
            put("id", t.id); put("title", t.title); put("artist", t.artist); put("durationSec", t.durationSec); put("artworkUrl", t.artworkUrl); put("source", t.source)
        }) } })
        root.put("favorites", org.json.JSONArray().apply { dao.allFavorites().forEach { put(org.json.JSONObject().put("trackId", it.trackId).put("addedAt", it.addedAt)) } })
        root.put("history", org.json.JSONArray().apply { dao.allHistory().forEach { put(org.json.JSONObject().put("trackId", it.trackId).put("playedAt", it.playedAt)) } })
        root.put("playlists", org.json.JSONArray().apply { dao.allPlaylists().forEach { put(org.json.JSONObject().put("id", it.id).put("name", it.name).put("customArtUri", it.customArtUri)) } })
        root.put("playlistTracks", org.json.JSONArray().apply { dao.allPlaylistTracks().forEach { put(org.json.JSONObject().put("playlistId", it.playlistId).put("trackId", it.trackId).put("addedAt", it.addedAt)) } })
        return root.toString(2)
    }

    suspend fun importBackup(json: String) {
        val root = org.json.JSONObject(json)
        require(root.optInt("version") == 1) { "Неподдерживаемая версия резервной копии" }
        fun array(name: String) = root.optJSONArray(name) ?: org.json.JSONArray()
        val tracks = (0 until array("tracks").length()).map { i -> array("tracks").getJSONObject(i).let { o ->
            TrackEntity(o.getString("id"), o.optString("title"), o.optString("artist"), o.optLong("durationSec"), o.optString("artworkUrl").takeIf { it != "null" && it.isNotBlank() }, o.optString("source"))
        } }
        val favorites = (0 until array("favorites").length()).map { i -> array("favorites").getJSONObject(i).let { FavoriteEntity(it.getString("trackId"), it.optLong("addedAt")) } }
        val history = (0 until array("history").length()).map { i -> array("history").getJSONObject(i).let { HistoryEntity(it.getString("trackId"), it.optLong("playedAt")) } }
        val playlists = (0 until array("playlists").length()).map { i -> array("playlists").getJSONObject(i).let { PlaylistEntity(it.getLong("id"), it.getString("name"), it.optString("customArtUri").takeIf { uri -> uri.isNotBlank() && uri != "null" }) } }
        val playlistTracks = (0 until array("playlistTracks").length()).map { i -> array("playlistTracks").getJSONObject(i).let { PlaylistTrackEntity(it.getLong("playlistId"), it.getString("trackId"), it.optLong("addedAt")) } }
        dao.restoreData(tracks, favorites, history, playlists, playlistTracks)
        root.optJSONObject("settings")?.let { o ->
            fun <T : Enum<T>> enumValue(values: Array<T>, key: String, fallback: T): T = values.firstOrNull { it.name == o.optString(key) } ?: fallback
            val old = settings.settings.value
            settings.update(old.copy(
                playerStyle = enumValue(PlayerStyle.values(), "playerStyle", old.playerStyle),
                slider = enumValue(SliderStyle.values(), "slider", old.slider),
                theme = enumValue(AccentTheme.values(), "theme", old.theme),
                coverFilter = enumValue(CoverFilter.values(), "coverFilter", old.coverFilter),
                accentFromCover = o.optBoolean("accentFromCover", old.accentFromCover),
                centeredTitle = o.optBoolean("centeredTitle", old.centeredTitle),
                glassOpacity = o.optDouble("glassOpacity", old.glassOpacity.toDouble()).toFloat(),
                glassBlur = o.optDouble("glassBlur", old.glassBlur.toDouble()).toFloat(),
                searchPriority = enumValue(SearchPriority.values(), "searchPriority", old.searchPriority),
                audioQuality = enumValue(AudioQuality.values(), "audioQuality", old.audioQuality),
                autoLyrics = o.optBoolean("autoLyrics", old.autoLyrics)
            ))
        }
    }


    fun isFavorite(id: String) = dao.isFavorite(id)

    suspend fun setFavorite(track: Track, favorite: Boolean) {
        if (favorite) {
            dao.upsertTrack(track.toEntity())
            dao.addFavorite(FavoriteEntity(track.id, System.currentTimeMillis()))
        } else {
            dao.removeFavorite(track.id)
        }
    }

    suspend fun addToHistory(track: Track) {
        dao.upsertTrack(track.toEntity())
        dao.addHistory(HistoryEntity(track.id, System.currentTimeMillis()))
    }

    suspend fun createPlaylist(name: String) = dao.createPlaylist(PlaylistEntity(name = name))
    suspend fun updatePlaylist(playlist: PlaylistEntity) = dao.updatePlaylist(playlist)
    fun recentSearches() = settings.recentSearches()
    fun addSearch(query: String) = settings.addSearch(query)
    fun removeSearch(query: String) = settings.removeSearch(query)
    fun clearSearches() = settings.clearSearches()
    suspend fun deletePlaylist(playlist: PlaylistEntity) = dao.deletePlaylist(playlist)
    fun playlistTracks(id: Long) = dao.playlistTracks(id).asTracks()

    suspend fun addToPlaylist(playlistId: Long, track: Track) {
        dao.upsertTrack(track.toEntity())
        dao.addToPlaylist(PlaylistTrackEntity(playlistId, track.id, System.currentTimeMillis()))
    }

    suspend fun removeFromPlaylist(playlistId: Long, trackId: String) =
        dao.removeFromPlaylist(playlistId, trackId)

    private fun Flow<List<TrackEntity>>.asTracks() = map { list -> list.map { it.toTrack() } }
}
