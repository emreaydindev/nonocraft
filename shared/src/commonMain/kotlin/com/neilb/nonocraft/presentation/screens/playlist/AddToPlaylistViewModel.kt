package com.neilb.nonocraft.presentation.screens.playlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.use_case.playlist.CreatePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylists
import com.neilb.nonocraft.domain.use_case.playlist.SetPuzzleInPlaylist
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddToPlaylistUiState(
    val isLoading: Boolean = true,
    /** The list failed to load. */
    val error: ErrorCode? = null,
    /** The player's playlists; [Playlist.containsPuzzle] is the check mark. */
    val playlists: List<Playlist> = emptyList(),
    /** Playlists with an add or remove in flight. */
    val pendingIds: Set<String> = emptySet(),
    val isCreating: Boolean = false,
    /** Why the last create failed; cleared on the next try. */
    val createError: ErrorCode? = null,
    /** Bumped after each create so the UI can clear its text field. */
    val createdCount: Int = 0,
    /** An add or remove failed (the check mark went back). */
    val actionFailed: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && error == null && playlists.isEmpty()
}

/**
 * The add-to-playlist picker for one puzzle: the player's playlists with a check on the ones holding
 * it; a tap adds or removes it, and a new playlist can be made with the puzzle already in.
 * Reads `puzzleId` from the [SavedStateHandle].
 */
class AddToPlaylistViewModel(
    savedStateHandle: SavedStateHandle,
    private val getPlaylists: GetPlaylists,
    private val createPlaylist: CreatePlaylist,
    private val setPuzzleInPlaylist: SetPuzzleInPlaylist,
) : ViewModel() {

    private val puzzleId: String = savedStateHandle[PUZZLE_ID_KEY] ?: ""

    private val _uiState = MutableStateFlow(AddToPlaylistUiState())
    val uiState: StateFlow<AddToPlaylistUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = it.playlists.isEmpty(), error = null) }
        loadJob = viewModelScope.launch {
            val result = getPlaylists(forPuzzleId = puzzleId)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> it.copy(isLoading = false, playlists = result.data.orEmpty())
                    is Resource.Error -> it.copy(isLoading = false, error = if (it.playlists.isEmpty()) result.error.code else null)
                    is Resource.Loading -> it
                }
            }
        }
    }

    /** Adds the puzzle to [playlistId], or removes it when it is already there; the check flips at once. */
    fun toggle(playlistId: String) {
        val state = _uiState.value
        if (playlistId in state.pendingIds) return
        val playlist = state.playlists.firstOrNull { it.id == playlistId } ?: return
        val add = !playlist.containsPuzzle
        setContains(playlistId, add, pending = true)
        viewModelScope.launch {
            val result = setPuzzleInPlaylist(playlistId, puzzleId, inPlaylist = add)
            if (result is Resource.Success) {
                _uiState.update { it.copy(pendingIds = it.pendingIds - playlistId) }
            } else {
                setContains(playlistId, !add, pending = false)
                _uiState.update { it.copy(actionFailed = true) }
            }
        }
    }

    /** A new playlist with this puzzle in it, at the top of the list. */
    fun create(name: String) {
        if (_uiState.value.isCreating) return
        _uiState.update { it.copy(isCreating = true, createError = null) }
        viewModelScope.launch {
            val result = createPlaylist(name, puzzleId)
            _uiState.update { state ->
                when (result) {
                    is Resource.Success -> {
                        val created = result.data!!
                        state.copy(
                            isCreating = false,
                            playlists = listOf(created) + state.playlists.filterNot { it.id == created.id },
                            createdCount = state.createdCount + 1,
                        )
                    }
                    is Resource.Error -> state.copy(isCreating = false, createError = result.error.code)
                    is Resource.Loading -> state
                }
            }
        }
    }

    /** The failure message was shown (failed toggle or create). */
    fun dismissActionFailed() {
        _uiState.update { it.copy(actionFailed = false, createError = null) }
    }

    private fun setContains(playlistId: String, contains: Boolean, pending: Boolean) {
        _uiState.update { state ->
            state.copy(
                playlists = state.playlists.map { p ->
                    if (p.id != playlistId || p.containsPuzzle == contains) p
                    else p.copy(containsPuzzle = contains, postCount = (p.postCount + if (contains) 1 else -1).coerceAtLeast(0))
                },
                pendingIds = if (pending) state.pendingIds + playlistId else state.pendingIds - playlistId,
            )
        }
    }

    companion object {
        const val PUZZLE_ID_KEY = "puzzleId"
    }
}
