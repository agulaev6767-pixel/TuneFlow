package com.example.sociomusic.data.local

import androidx.room.*
import com.example.sociomusic.data.Track

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val artworkUrl: String?,
    val source: String
) {
    fun toTrack() = Track(id, title, artist, durationSec, artworkUrl, source)
}

fun Track.toEntity() = TrackEntity(id, title, artist, durationSec, artworkUrl, source)

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val trackId: String, val addedAt: Long)

@Entity(tableName = "history")
data class HistoryEntity(@PrimaryKey val trackId: String, val playedAt: Long)

@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val customArtUri: String? = null)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [ForeignKey(
        entity = PlaylistEntity::class,
        parentColumns = ["id"],
        childColumns = ["playlistId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class PlaylistTrackEntity(val playlistId: Long, val trackId: String, val addedAt: Long)

data class PlaylistArtwork(val playlistId: Long, val artworkUrl: String?)


@Entity(tableName = "listen_events", indices = [Index("timestamp"), Index("trackId")])
data class ListenEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val title: String,
    val artist: String,
    val artUrl: String?,
    val source: String,
    val durationPlayedMs: Long,
    val timestamp: Long,
    val hourOfDay: Int
)

@Entity(tableName = "downloaded_tracks")
data class DownloadedTrackEntity(@PrimaryKey val trackId: String, val downloadedAt: Long, val streamUrl: String)
