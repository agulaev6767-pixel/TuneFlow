package com.example.tuneflow.data

import com.example.tuneflow.data.local.*
import com.example.tuneflow.data.remote.LrcLibApi
import com.example.tuneflow.data.remote.MusicSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val source: MusicSource,
    private val lrcLib: LrcLibApi,
    private val dao: MusicDao
) {
    suspend fun search(query: String) = source.search(query.trim())
    suspend fun lyrics(track: Track) = lrcLib.find(track)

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
