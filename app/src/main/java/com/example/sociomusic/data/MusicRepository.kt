package com.example.sociomusic.data

import com.example.sociomusic.data.local.*
import com.example.sociomusic.data.remote.LrcLibApi
import com.example.sociomusic.data.remote.MusicSource
import com.example.sociomusic.data.WaveSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val source: MusicSource,
    private val lrcLib: LrcLibApi,
    private val dao: MusicDao,
    val settings: com.example.sociomusic.data.SettingsStore
) {
    suspend fun search(query: String, sourceMode: WaveSource = WaveSource.ALL) = source.search(query.trim(), sourceMode)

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
                val results = source.search(query, WaveSource.ALL)
                val best = results.firstOrNull()
                if (best != null) importedTracks += best
            }
            onProgress(index + 1, lines.size)
        }
        val unique = importedTracks.distinctBy { it.id }
        if (unique.isNotEmpty()) dao.savePlaylistWithTracks(playlistName, unique.map { it.toEntity() })
        return unique.size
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
