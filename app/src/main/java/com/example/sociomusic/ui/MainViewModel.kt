@file:OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)

package com.example.sociomusic.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sociomusic.App
import com.example.sociomusic.data.Lyrics
import com.example.sociomusic.data.Track
import com.example.sociomusic.data.WaveSource
import com.example.sociomusic.data.local.PlaylistEntity
import com.example.sociomusic.data.local.ListenEventEntity
import com.example.sociomusic.playback.PlayerConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class SearchState(val loading: Boolean = false, val results: List<Track> = emptyList(), val error: String? = null)

data class LyricsState(val loading: Boolean = true, val lyrics: Lyrics? = null, val error: String? = null)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as App).repository
    val player = PlayerConnection(app)
    val query = MutableStateFlow("")
    private val _recentSearches = MutableStateFlow(repo.recentSearches())
    val recentSearches = _recentSearches.asStateFlow()
    fun recordSearch(value: String) { repo.addSearch(value); _recentSearches.value = repo.recentSearches() }
    fun removeSearch(value: String) { repo.removeSearch(value); _recentSearches.value = repo.recentSearches() }
    fun clearSearches() { repo.clearSearches(); _recentSearches.value = emptyList() }
    fun renamePlaylist(playlist: PlaylistEntity, name: String, artUri: String?) = viewModelScope.launch {
        repo.updatePlaylist(playlist.copy(name = name.trim().ifBlank { playlist.name }, customArtUri = artUri))
        openedPlaylist.value = playlist.copy(name = name.trim().ifBlank { playlist.name }, customArtUri = artUri)
    }
    fun addTrackToOpenedPlaylist(track: Track) { openedPlaylist.value?.let { addToPlaylist(it.id, track) } }
    private val current = player.state.map { it.track }.distinctUntilChangedBy { it?.id }

    val search = combine(query.map { it.trim() }.distinctUntilChanged().debounce(500), repo.settings.settings) { q, prefs ->
        q to when (prefs.searchPriority) {
            com.example.sociomusic.data.SearchPriority.ALL -> WaveSource.ALL
            com.example.sociomusic.data.SearchPriority.SOUNDCLOUD -> WaveSource.SOUNDCLOUD
            com.example.sociomusic.data.SearchPriority.YOUTUBE_MUSIC -> WaveSource.OFFICIAL
        }
    }.transformLatest { (q, sourceMode) ->
        if (q.isEmpty()) emit(SearchState()) else {
            emit(SearchState(loading = true))
            emit(try {
                repo.addSearch(q); _recentSearches.value = repo.recentSearches()
                SearchState(results = repo.search(q, sourceMode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState(error = e.message ?: "Ошибка сети")
            })
        }
    }.hold(SearchState())

    private val lyricsVersion = MutableStateFlow(0)
    val candidates = MutableStateFlow<List<com.example.sociomusic.data.remote.LyricsCandidate>>(emptyList())
    val manualStatus = MutableStateFlow("")
    private var manualJob: Job? = null

    fun searchLyrics(query: String) {
        manualJob?.cancel()
        candidates.value = emptyList()
        manualStatus.value = "Ищем…"
        manualJob = viewModelScope.launch {
            try {
                candidates.value = repo.searchLyrics(query)
                manualStatus.value = if (candidates.value.isEmpty()) "Ничего не найдено" else ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                manualStatus.value = "Ошибка: ${e.message}"
            }
        }
    }

    fun chooseLyrics(trackId: String, json: String) {
        repo.chooseLyrics(trackId, json)
        lyricsVersion.value++
    }

    val lyrics = combine(current, lyricsVersion) { track, _ -> track }.transformLatest { track ->
        emit(LyricsState())
        if (track != null) emit(
            try {
                val auto = repo.settings.settings.value.autoLyrics
                LyricsState(false, if (auto || repo.settings.savedLyrics(track.id) != null) repo.lyrics(track) else null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LyricsState(false, error = e.message)
            }
        )
    }.hold(LyricsState())

    val liked = current.flatMapLatest { it?.let { t -> repo.isFavorite(t.id) } ?: flowOf(false) }.hold(false)
    val favorites = repo.favorites.hold(emptyList())
    val recent = repo.recent.hold(emptyList())
    val downloaded = repo.downloaded.hold(emptyList())
    val downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val repeatMix = MutableStateFlow<List<Track>>(emptyList())
    val nightMix = MutableStateFlow<List<Track>>(emptyList())
    fun downloadTrack(track: Track) = viewModelScope.launch {
        downloadProgress.update { it + (track.id to 0f) }
        try { repo.download(track) { p -> downloadProgress.update { it + (track.id to p) } } }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { downloadProgress.update { it - track.id }; android.widget.Toast.makeText(getApplication(), "Не удалось скачать: ${e.message}", android.widget.Toast.LENGTH_LONG).show() }
    }
    fun refreshSmartMixes() = viewModelScope.launch { repeatMix.value = repo.repeatMix(); nightMix.value = repo.nightMix() }
    fun playMix(items: List<Track>) { if (items.isNotEmpty()) player.play(items, 0) }
    suspend fun translateLine(text: String): String = repo.translateToRussian(text)
    val playlists = repo.playlists.hold(emptyList())
    val playlistArtworks = repo.playlistArtworks.hold(emptyList())
    val historyCount = repo.historyCount.hold(0)
    val favoriteCount = repo.favoriteCount.hold(0)
    val playlistCount = repo.playlistCount.hold(0)
    val openedPlaylist = MutableStateFlow<PlaylistEntity?>(null)
    val playlistTracks = openedPlaylist
        .flatMapLatest { it?.let { p -> repo.playlistTracks(p.id) } ?: flowOf(emptyList()) }
        .hold(emptyList())

    private fun <T> Flow<T>.hold(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val settings = repo.settings.settings
    fun update(value: com.example.sociomusic.data.AppSettings) = repo.settings.update(value)

    val mood = MutableStateFlow<String?>(null)
    val waveSource = MutableStateFlow(WaveSource.ALL)
    val playlistImportStatus = MutableStateFlow("")
    val playlistImportBusy = MutableStateFlow(false)
    val waveStatus = MutableStateFlow("")
    private val waveIds = mutableSetOf<String>()
    private var waveActive = false
    private var waveJob: Job? = null

    init {
        viewModelScope.launch {
            player.state.collect { s ->
                val id = s.track?.id ?: return@collect
                if (!waveActive) return@collect
                if (id !in waveIds) waveActive = false // включили что-то другое
                else if (s.remaining < 3 && waveJob?.isActive != true) waveJob = launch { loadWave(false) }
            }
        }
    }

    fun startWave() {
        waveJob?.cancel()
        waveActive = false
        waveIds.clear()
        waveJob = viewModelScope.launch { loadWave(true) }
    }

    /** Запросы строятся из настроения и артистов из избранного и истории. */
    private suspend fun loadWave(restart: Boolean) {
        waveStatus.value = "Подбираем треки…"
        try {
            val known = (repo.favorites.first() + repo.recent.first()).map { it.artist }.distinct().shuffled()
            val currentTrack = player.state.value.track
            val queries = buildList {
                mood.value?.let { add(it) }
                currentTrack?.artist?.takeIf { it.isNotBlank() }?.let { add("похожие на $it") }
                addAll(known.take(if (mood.value == null) 3 else 1))
                if (isEmpty()) add("популярная музыка")
            }.distinct()
            var found = queries.flatMap { repo.search(it, waveSource.value).shuffled().take(12) }
                .distinctBy { it.id }
                .filter { it.id !in waveIds && it.durationSec in 0L..900L }
                .shuffled()
            if (found.isEmpty() && !restart) {
                // Если текущий набор источника исчерпан, начинаем новый radio-поиск,
                // сохраняя текущую композицию вне повторной выдачи.
                val currentId = player.state.value.track?.id
                waveIds.clear()
                if (currentId != null) waveIds += currentId
                val radioQueries = buildList {
                    mood.value?.let { add("$it radio") }
                    currentTrack?.artist?.takeIf { it.isNotBlank() }?.let { add("$it radio") }
                    add("popular music radio 2026")
                }.distinct()
                found = radioQueries.flatMap { repo.search(it, waveSource.value).shuffled().take(12) }
                    .distinctBy { it.id }
                    .filter { it.id !in waveIds && it.durationSec in 0L..900L }
                    .shuffled()
            }
            waveStatus.value = if (found.isEmpty()) "Источники пока не нашли новые треки" else ""
            if (found.isEmpty()) return
            waveIds += found.map { it.id }
            if (restart) {
                if (player.state.value.shuffle) player.toggleShuffle()
                player.play(found, 0)
                waveActive = true
            } else player.append(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            waveStatus.value = "Волна не загрузилась: ${e.message}"
            delay(10_000)
        }
    }


    fun importPlaylistFromUrl(url: String, name: String = "") = viewModelScope.launch {
        if (playlistImportBusy.value) return@launch
        playlistImportBusy.value = true
        playlistImportStatus.value = "Загружаем плейлист…"
        try {
            val (_, count) = repo.importYoutubePlaylist(url, name)
            playlistImportStatus.value = "Добавлено треков: $count"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            playlistImportStatus.value = "Не удалось импортировать: ${e.message ?: "ошибка сети"}"
        } finally {
            playlistImportBusy.value = false
        }
    }

    fun importPlaylistFromText(name: String, text: String) = viewModelScope.launch {
        if (playlistImportBusy.value) return@launch
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            playlistImportStatus.value = "Добавьте хотя бы одну строку «Артист - Название»"
            return@launch
        }
        playlistImportBusy.value = true
        playlistImportStatus.value = "Ищем треки: 0/${lines.size}"
        try {
            val count = repo.importTextPlaylist(name, lines) { done, total ->
                playlistImportStatus.value = "Ищем треки: $done/$total"
            }
            playlistImportStatus.value = "Создан плейлист. Найдено треков: $count из ${lines.size}"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            playlistImportStatus.value = "Импорт не завершён: ${e.message ?: "ошибка сети"}"
        } finally {
            playlistImportBusy.value = false
        }
    }

    fun clearPlaylistImportStatus() { playlistImportStatus.value = "" }

    fun newPlaylist(name: String) = viewModelScope.launch { repo.createPlaylist(name) }

    fun clearHistory() = viewModelScope.launch { repo.clearHistory() }

    suspend fun listenEventsBetween(from: Long, until: Long): List<ListenEventEntity> = repo.listenEventsBetween(from, until)

    suspend fun exportBackup() = repo.exportBackup()
    suspend fun importBackup(json: String) = repo.importBackup(json)

    fun openPlaylist(playlist: PlaylistEntity) { openedPlaylist.value = playlist }

    fun playPlaylist(playlist: PlaylistEntity, shuffle: Boolean = false) = viewModelScope.launch {
        openedPlaylist.value = playlist
        val tracks = repo.playlistTracks(playlist.id).first()
        if (tracks.isNotEmpty()) player.play(if (shuffle) tracks.shuffled() else tracks, 0)
    }

    fun likeCurrent() { val track = player.state.value.track ?: return; viewModelScope.launch { repo.setFavorite(track, true) } }

    fun toggleLike() {
        val track = player.state.value.track ?: return
        viewModelScope.launch { repo.setFavorite(track, !liked.value) }
    }

    fun addToPlaylist(id: Long, track: Track) = viewModelScope.launch { repo.addToPlaylist(id, track) }

    fun createPlaylist(name: String, track: Track) = viewModelScope.launch {
        repo.addToPlaylist(repo.createPlaylist(name), track)
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) = viewModelScope.launch { repo.removeFromPlaylist(playlistId, trackId) }

    fun removeFromPlaylist(trackId: String) = viewModelScope.launch {
        openedPlaylist.value?.let { repo.removeFromPlaylist(it.id, trackId) }
    }

    fun deletePlaylist() = viewModelScope.launch {
        openedPlaylist.value?.let { repo.deletePlaylist(it) }
        openedPlaylist.value = null
    }

    override fun onCleared() = player.release()
}
