package com.example.sociomusic.data

/** id = адрес страницы трека: он постоянный, в отличие от ссылки на поток. */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val artworkUrl: String?,
    val source: String
)

data class AudioSource(val url: String, val isHls: Boolean)

enum class WaveSource { ALL, SOUNDCLOUD, OFFICIAL }

data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(val synced: List<LyricLine>, val plain: String?, val instrumental: Boolean)
