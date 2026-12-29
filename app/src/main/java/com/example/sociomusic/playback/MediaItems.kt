package com.example.sociomusic.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.sociomusic.data.Track

fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setUri(id) // постоянный адрес страницы; поток ищется перед воспроизведением
    .setCustomCacheKey(id)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setArtworkUri(artworkUrl?.let(Uri::parse))
            .setExtras(Bundle().apply {
                putLong("duration", durationSec)
                putString("source", source)
            })
            .build()
    )
    .build()

fun MediaItem.toTrack() = Track(
    id = mediaId,
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString().orEmpty(),
    durationSec = mediaMetadata.extras?.getLong("duration") ?: 0L,
    artworkUrl = mediaMetadata.artworkUri?.toString(),
    source = mediaMetadata.extras?.getString("source").orEmpty()
)
