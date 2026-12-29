@file:OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)

package com.example.tuneflow.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tuneflow.App
import com.example.tuneflow.data.Lyrics
import com.example.tuneflow.data.Track
import com.example.tuneflow.data.local.PlaylistEntity
import com.example.tuneflow.playback.PlayerConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class SearchState(val loading: Boolean = false, val results: List<Track> = emptyList(), val error: String? = null)

data class LyricsState(val loading: Boolean = true, val lyrics: Lyrics? = null, val error: String? = null)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as App).repository
    val player = PlayerConnection(app)
    val query = MutableStateFlow("")
    private val current = player.state.map { it.track }.distinctUntilChangedBy { it?.id }

    val search = query.map { it.trim() }.distinctUntilChanged().debounce(500)
        .transformLatest { q ->
            if (q.isEmpty()) emit(SearchState()) else {
                emit(SearchState(loading = true))
                emit(
                    try {
                        SearchState(results = repo.search(q))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        SearchState(error = e.message ?: "Ошибка сети")
                    }
                )
            }
        }.hold(SearchState())

    val lyrics = current.transformLatest { track ->
        emit(LyricsState())
        if (track != null) emit(
            try {
                LyricsState(false, repo.lyrics(track))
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
    val playlists = repo.playlists.hold(emptyList())
    val openedPlaylist = MutableStateFlow<PlaylistEntity?>(null)
    val playlistTracks = openedPlaylist
        .flatMapLatest { it?.let { p -> repo.playlistTracks(p.id) } ?: flowOf(emptyList()) }
        .hold(emptyList())

    private fun <T> Flow<T>.hold(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    fun toggleLike() {
        val track = player.state.value.track ?: return
        viewModelScope.launch { repo.setFavorite(track, !liked.value) }
    }

    fun addToPlaylist(id: Long, track: Track) = viewModelScope.launch { repo.addToPlaylist(id, track) }

    fun createPlaylist(name: String, track: Track) = viewModelScope.launch {
        repo.addToPlaylist(repo.createPlaylist(name), track)
    }

    fun removeFromPlaylist(trackId: String) = viewModelScope.launch {
        openedPlaylist.value?.let { repo.removeFromPlaylist(it.id, trackId) }
    }

    fun deletePlaylist() = viewModelScope.launch {
        openedPlaylist.value?.let { repo.deletePlaylist(it) }
        openedPlaylist.value = null
    }

    override fun onCleared() = player.release()
}
