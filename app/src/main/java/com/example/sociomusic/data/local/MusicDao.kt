package com.example.sociomusic.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun markDownloaded(item: DownloadedTrackEntity)
    @Query("DELETE FROM downloaded_tracks WHERE trackId = :id") suspend fun removeDownloaded(id: String)
    @Query("SELECT streamUrl FROM downloaded_tracks WHERE trackId = :id") suspend fun downloadedStream(id: String): String?
    @Query("SELECT t.* FROM tracks t JOIN downloaded_tracks d ON d.trackId = t.id ORDER BY d.downloadedAt DESC") fun downloadedTracks(): Flow<List<TrackEntity>>
    @Query("SELECT trackId FROM downloaded_tracks") suspend fun downloadedIds(): List<String>
    @Query("SELECT t.* FROM tracks t JOIN (SELECT trackId, COUNT(*) AS total FROM listen_events WHERE timestamp >= :since GROUP BY trackId ORDER BY total DESC LIMIT 20) e ON e.trackId=t.id") suspend fun repeatTracks(since: Long): List<TrackEntity>
    @Query("SELECT t.* FROM tracks t JOIN (SELECT trackId, COUNT(*) AS n FROM listen_events WHERE hourOfDay >= 22 OR hourOfDay < 4 GROUP BY trackId ORDER BY n DESC LIMIT 20) e ON e.trackId=t.id") suspend fun nightTracks(): List<TrackEntity>
    @Insert suspend fun insertListenEvent(event: ListenEventEntity): Long
    @Update suspend fun updateListenEvent(event: ListenEventEntity)
    @Query("SELECT * FROM listen_events ORDER BY timestamp DESC") suspend fun allListenEvents(): List<ListenEventEntity>
    @Query("SELECT * FROM listen_events WHERE timestamp >= :from AND timestamp < :until ORDER BY timestamp DESC") suspend fun listenEventsBetween(from: Long, until: Long): List<ListenEventEntity>

    @Upsert suspend fun upsertTrack(track: TrackEntity)
    @Upsert suspend fun upsertTracks(items: List<TrackEntity>)

    @Query("SELECT * FROM tracks") suspend fun allTracks(): List<TrackEntity>
    @Query("SELECT * FROM tracks WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' ORDER BY title LIMIT 40") suspend fun searchLocalTracks(query: String): List<TrackEntity>
    @Query("SELECT * FROM favorites") suspend fun allFavorites(): List<FavoriteEntity>
    @Query("SELECT * FROM history") suspend fun allHistory(): List<HistoryEntity>
    @Query("SELECT * FROM playlists") suspend fun allPlaylists(): List<PlaylistEntity>
    @Query("SELECT * FROM playlist_tracks") suspend fun allPlaylistTracks(): List<PlaylistTrackEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreFavorites(items: List<FavoriteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restoreHistory(items: List<HistoryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restorePlaylists(items: List<PlaylistEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restorePlaylistTracks(items: List<PlaylistTrackEntity>)

    @Transaction
    suspend fun restoreData(tracks: List<TrackEntity>, favorites: List<FavoriteEntity>, history: List<HistoryEntity>, playlists: List<PlaylistEntity>, playlistTracks: List<PlaylistTrackEntity>) {
        upsertTracks(tracks)
        restorePlaylists(playlists)
        restoreFavorites(favorites)
        restoreHistory(history)
        restorePlaylistTracks(playlistTracks)
    }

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

    @Query("SELECT COUNT(*) FROM history")
    fun historyCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM favorites")
    fun favoriteCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM playlists")
    fun playlistCount(): Flow<Int>

    @Query("DELETE FROM history")
    suspend fun clearHistory()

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

    @Update suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Delete suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Query("SELECT t.* FROM tracks t JOIN playlist_tracks p ON p.trackId = t.id WHERE p.playlistId = :playlistId ORDER BY p.addedAt")
    fun playlistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT p.playlistId AS playlistId, t.artworkUrl AS artworkUrl FROM playlist_tracks p JOIN tracks t ON t.id = p.trackId ORDER BY p.addedAt LIMIT 500")
    fun playlistArtworks(): Flow<List<PlaylistArtwork>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addToPlaylist(item: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeFromPlaylist(playlistId: Long, trackId: String)
}
