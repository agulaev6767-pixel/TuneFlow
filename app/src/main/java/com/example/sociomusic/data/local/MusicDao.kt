package com.example.sociomusic.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Upsert suspend fun upsertTrack(track: TrackEntity)

    @Query("SELECT t.* FROM tracks t JOIN favorites f ON f.trackId = t.id ORDER BY f.addedAt DESC")
    fun favorites(): Flow<List<TrackEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :id)")
    fun isFavorite(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(item: FavoriteEntity): Long

    @Query("DELETE FROM favorites WHERE trackId = :id")
    suspend fun removeFavorite(id: String)

    @Query("SELECT t.* FROM tracks t JOIN history h ON h.trackId = t.id ORDER BY h.playedAt DESC LIMIT 50")
    fun recent(): Flow<List<TrackEntity>>

    @Upsert suspend fun addHistory(item: HistoryEntity)

    @Query("SELECT * FROM playlists ORDER BY name")
    fun playlists(): Flow<List<PlaylistEntity>>

    @Insert suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Transaction
    suspend fun savePlaylistWithTracks(name: String, tracks: List<TrackEntity>): Long {
        val playlistId = createPlaylist(PlaylistEntity(name = name))
        val now = System.currentTimeMillis()
        tracks.distinctBy { it.id }.forEachIndexed { index, track ->
            upsertTrack(track)
            addToPlaylist(PlaylistTrackEntity(playlistId, track.id, now + index))
        }
        return playlistId
    }

    @Delete suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Query("SELECT t.* FROM tracks t JOIN playlist_tracks p ON p.trackId = t.id WHERE p.playlistId = :playlistId ORDER BY p.addedAt")
    fun playlistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addToPlaylist(item: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeFromPlaylist(playlistId: Long, trackId: String)
}
