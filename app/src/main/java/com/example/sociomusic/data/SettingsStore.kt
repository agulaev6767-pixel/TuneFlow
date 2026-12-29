package com.example.sociomusic.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PlayerStyle { NORMAL, VINYL, FULL }
enum class SliderStyle { THIN, IOS, WAVE }
enum class AccentTheme { AMOLED, CRIMSON, VIOLET, AQUA, SAKURA }
enum class CoverFilter { NONE, MONO, SEPIA, SATURATE }
enum class SearchPriority { ALL, SOUNDCLOUD, YOUTUBE_MUSIC }
enum class AudioQuality { AUTO, HIGH, STANDARD }

data class AppSettings(
    val playerStyle: PlayerStyle = PlayerStyle.NORMAL,
    val slider: SliderStyle = SliderStyle.THIN,
    val theme: AccentTheme = AccentTheme.AMOLED,
    val coverFilter: CoverFilter = CoverFilter.NONE,
    val accentFromCover: Boolean = true,
    val glassStrength: Float = 0.62f,
    val centeredTitle: Boolean = true,
    val glassOpacity: Float = 0.72f,
    val glassBlur: Float = 0.55f,
    val searchPriority: SearchPriority = SearchPriority.ALL,
    val audioQuality: AudioQuality = AudioQuality.AUTO,
    val autoLyrics: Boolean = true,
    val cyberCassette: Boolean = false,
    val btAutoWave: Boolean = false
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings = _settings.asStateFlow()

    private inline fun <reified T : Enum<T>> read(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    private fun load() = AppSettings(
        read("player", PlayerStyle.NORMAL), read("slider", SliderStyle.THIN),
        read("theme", AccentTheme.AMOLED), read("filter", CoverFilter.NONE),
        prefs.getBoolean("coverAccent", true),
        prefs.getFloat("glassStrength", 0.62f),
        prefs.getBoolean("centeredTitle", true),
        prefs.getFloat("glassOpacity", 0.72f),
        prefs.getFloat("glassBlur", 0.55f),
        read("searchPriority", SearchPriority.ALL),
        read("audioQuality", AudioQuality.AUTO),
        prefs.getBoolean("autoLyrics", true),
        prefs.getBoolean("cyberCassette", false),
        prefs.getBoolean("btAutoWave", false)
    )

    fun update(value: AppSettings) {
        prefs.edit()
            .putString("player", value.playerStyle.name).putString("slider", value.slider.name)
            .putString("theme", value.theme.name).putString("filter", value.coverFilter.name)
            .putBoolean("coverAccent", value.accentFromCover)
            .putFloat("glassStrength", value.glassStrength.coerceIn(0.15f, 0.95f))
            .putBoolean("centeredTitle", value.centeredTitle)
            .putFloat("glassOpacity", value.glassOpacity.coerceIn(0.1f, 1f))
            .putFloat("glassBlur", value.glassBlur.coerceIn(0f, 1f))
            .putString("searchPriority", value.searchPriority.name)
            .putString("audioQuality", value.audioQuality.name)
            .putBoolean("autoLyrics", value.autoLyrics)
            .putBoolean("btAutoWave", value.btAutoWave)
            .putBoolean("cyberCassette", value.cyberCassette).apply()
        _settings.value = value
    }

    fun recentSearches(): List<String> = prefs.getString("recent_searches", "").orEmpty().split("\n").filter { it.isNotBlank() }.take(15)
    fun addSearch(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        val next = (listOf(q) + recentSearches().filterNot { it.equals(q, true) }).take(15)
        prefs.edit().putString("recent_searches", next.joinToString("\n")).apply()
    }
    fun removeSearch(query: String) = prefs.edit().putString("recent_searches", recentSearches().filterNot { it == query }.joinToString("\n")).apply()
    fun clearSearches() = prefs.edit().remove("recent_searches").apply()

    /** Тексты, выбранные вручную. */
    fun savedLyrics(trackId: String) = prefs.getString("lyrics:$trackId", null)
    fun saveLyrics(trackId: String, json: String) = prefs.edit().putString("lyrics:$trackId", json).apply()
}
