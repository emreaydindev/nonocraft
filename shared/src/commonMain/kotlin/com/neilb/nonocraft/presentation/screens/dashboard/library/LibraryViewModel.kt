package com.neilb.nonocraft.presentation.screens.dashboard.library

import kotlinx.coroutines.coroutineScope
import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.domain.model.registeredId
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import com.neilb.nonocraft.domain.use_case.library.GetLibraryCounts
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
import com.neilb.nonocraft.domain.use_case.offline.ObserveDownloads

data class LibraryUiState(
    val likedArtsCount: Int = 0,
    /** Puzzles kept on this device for offline play (D§6), manual and auto. */
    val downloadedLevelsCount: Int = 0,
    val sharedArtsCount: Int = 0,
    /** Local crafting drafts on this device. */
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
    private val getLibraryCounts: GetLibraryCounts,
    playlistRepository: PlaylistRepository,
    craftDraftRepository: CraftDraftRepository,
    private val sessionManager: SessionManager,
    observeDownloads: ObserveDownloads,
    reload: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(isSignedIn = sessionManager.userProfile.value?.registeredId() != null))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _uiEvent = Channel<LibraryUiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        viewModelScope.launch { reload.events.collect { reloadAll() } }
        viewModelScope.launch {
            observeDownloads().collect { list -> _uiState.update { it.copy(downloadedLevelsCount = list.size) } }
        }
        viewModelScope.launch {
            craftDraftRepository.drafts.collect { drafts -> _uiState.update { it.copy(draftArtsCount = drafts.size) } }
        }
        viewModelScope.launch {
            playlistRepository.playlists.collect { list -> _uiState.update { it.copy(playlists = list.orEmpty()) } }
        }
        viewModelScope.launch {
            // A puzzle went in or out somewhere: the deck on that playlist's cover changes.
            playlistRepository.contentChanges.collect { getPlaylists() }
        }
        viewModelScope.launch {
            // Load on start and again whenever the account changes (sign-in, sign-out).
            // A silent guest account has counts, but playlists need a real one.
            sessionManager.userProfile.map { it?.id to it?.registeredId() }.distinctUntilChanged().collect { (_, registeredId) ->
                _uiState.update { it.copy(isSignedIn = registeredId != null) }
                if (registeredId != null) getPlaylists()
                loadCounts()
            }
        }
    }

    /** Server counts again (back on the screen after liking, solving or publishing elsewhere). */
    fun refresh() {
        viewModelScope.launch { loadCounts() }
    }

    /** Playlists and counts; returns when both are there (pull to refresh). */
    suspend fun reloadAll() = coroutineScope {
        if (_uiState.value.isSignedIn) launch { getPlaylists() }
        loadCounts()
    }

    /** Liked, solved, shared and dailies from the server; guests have none. Downloads are local. */
    private suspend fun loadCounts() {
        if (sessionManager.userProfile.value == null) {
            _uiState.update { it.copy(likedArtsCount = 0, sharedArtsCount = 0, completedLevelsCount = 0, completedDailiesCount = 0) }
            return
        }
        val counts = (getLibraryCounts() as? Resource.Success)?.data ?: return
        _uiState.update {
            it.copy(
                likedArtsCount = counts.liked,
                sharedArtsCount = counts.shared,
                completedLevelsCount = counts.solved,
                completedDailiesCount = counts.dailies,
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