package com.neilb.nonocraft.presentation.screens.dashboard.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import com.neilb.nonocraft.domain.use_case.playlist.CreatePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylists
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val likedArtsCount: Int = 0,
    val downloadedLevelsCount: Int = 0,
    val sharedArtsCount: Int = 0,
    val draftArtsCount: Int = 0,
    val completedLevelsCount: Int = 0,
    val completedDailiesCount: Int = 0,
    /** The player's playlists, newest first (from the shared cache). */
    val playlists: List<Playlist> = emptyList(),
    /** Guests have no playlists; the "New playlist" tile is hidden. */
    val isSignedIn: Boolean = false,
)

sealed interface LibraryAction {
    data class OnCategoryClick(val categoryId: String) : LibraryAction
    data class OnPlaylistClick(val playlistId: String) : LibraryAction
    object OnCreatePlaylist : LibraryAction
    data class OnCreatePlaylistSubmit(val name: String) : LibraryAction
}

sealed interface LibraryUiEvent {
    data class NavigateToCategory(val categoryId: String) : LibraryUiEvent
    data class NavigateToPlaylist(val playlistId: String) : LibraryUiEvent
    object ShowCreatePlaylistDialog : LibraryUiEvent
    /** Creating a playlist failed (network, invalid name). */
    object CreatePlaylistFailed : LibraryUiEvent
}

class LibraryViewModel(
    private val getPlaylists: GetPlaylists,
    private val createPlaylist: CreatePlaylist,
    playlistRepository: PlaylistRepository,
    sessionManager: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(isSignedIn = sessionManager.userProfile.value != null))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _uiEvent = Channel<LibraryUiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        loadLibraryData()
        viewModelScope.launch {
            playlistRepository.playlists.collect { list -> _uiState.update { it.copy(playlists = list.orEmpty()) } }
        }
        viewModelScope.launch {
            // Load on start and again whenever the account changes (sign-in, sign-out).
            sessionManager.userProfile.map { it?.id }.distinctUntilChanged().collect { userId ->
                _uiState.update { it.copy(isSignedIn = userId != null) }
                if (userId != null) getPlaylists()
            }
        }
    }

    private fun loadLibraryData() {
        _uiState.update {
            it.copy(
                likedArtsCount = 156,
                downloadedLevelsCount = 12,
                sharedArtsCount = 8,
                draftArtsCount = 3,
                completedLevelsCount = 42,
                completedDailiesCount = 18
            )
        }
    }

    fun handleAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.OnCategoryClick -> {
                viewModelScope.launch {
                    _uiEvent.send(LibraryUiEvent.NavigateToCategory(action.categoryId))
                }
            }
            is LibraryAction.OnPlaylistClick -> {
                viewModelScope.launch {
                    _uiEvent.send(LibraryUiEvent.NavigateToPlaylist(action.playlistId))
                }
            }
            is LibraryAction.OnCreatePlaylist -> {
                viewModelScope.launch {
                    _uiEvent.send(LibraryUiEvent.ShowCreatePlaylistDialog)
                }
            }
            is LibraryAction.OnCreatePlaylistSubmit -> {
                viewModelScope.launch {
                    // The new playlist reaches the list through the shared cache.
                    if (createPlaylist(action.name) !is Resource.Success) _uiEvent.send(LibraryUiEvent.CreatePlaylistFailed)
                }
            }
        }
    }
}