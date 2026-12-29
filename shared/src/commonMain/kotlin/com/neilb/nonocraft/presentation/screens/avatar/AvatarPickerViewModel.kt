package com.neilb.nonocraft.presentation.screens.avatar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetAvatarDrawing
import com.neilb.nonocraft.presentation.mapper.toPostItem
import com.neilb.nonocraft.presentation.model.PostItem
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AvatarPickerUiState(
    val isLoading: Boolean = true,
    val error: ErrorCode? = null,
    /** Drafts on this device first, then the player's own puzzles, then the ones they solved. */
    val puzzles: List<PostItem> = emptyList(),
    val currentPuzzleId: String? = null,
    /** The picture being saved. */
    val savingId: String? = null,
    val saveFailed: Boolean = false,
    /** The new picture is set: the picker closes. */
    val isDone: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && error == null && puzzles.isEmpty()

    /** Nothing to show yet; with drafts on screen the rest loads quietly. */
    val showsLoading: Boolean get() = isLoading && puzzles.isEmpty()
}

/** Picks the profile picture from the pictures the player may use: their drafts, their own puzzles and solved ones. */
class AvatarPickerViewModel(
    private val getLibraryPage: GetLibraryPage,
    private val setAvatar: SetAvatar,
    private val setAvatarDrawing: SetAvatarDrawing,
    private val drafts: CraftDraftRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AvatarPickerUiState(currentPuzzleId = sessionManager.userProfile.value?.avatarPuzzleId))
    val uiState: StateFlow<AvatarPickerUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Android keeps one picker per Profile tab: every opening looks again for new drawings and solved puzzles. */
    fun open() {
        if (!_uiState.value.isLoading) load()
    }

    /** The picker closed after a pick; without this the next opening would close at once. */
    fun closed() = _uiState.update { it.copy(isDone = false) }

    private fun draftItems(): List<PostItem> = drafts.drafts.value.filter { it.filledCount > 0 }.map { it.toPostItem(author = null) }

    fun load() {
        val me = sessionManager.userProfile.value?.id
        if (me == null) {
            _uiState.update { it.copy(isLoading = false, error = ErrorCode.UNAUTHORIZED) }
            return
        }
        // Drafts are on the phone, so they show at once; the server's pictures follow under them.
        _uiState.update { it.copy(isLoading = true, error = null, puzzles = draftItems() + it.puzzles.filterNot { p -> p.isDraft }) }
        viewModelScope.launch {
            val own = async { getLibraryPage(LibraryList.SHARED, me, 0) }
            val solved = async { getLibraryPage(LibraryList.SOLVED, me, 0) }
            val results = listOf(own.await(), solved.await())
            val puzzles = draftItems() + results.flatMap { it.data?.puzzles.orEmpty() }.distinctBy { it.id }.map { it.toPostItem() }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    puzzles = puzzles,
                    error = if (puzzles.isEmpty()) results.firstOrNull { r -> r is Resource.Error }?.error?.code else null,
                )
            }
        }
    }

    fun pick(puzzleId: String) {
        if (_uiState.value.savingId != null) return
        _uiState.update { it.copy(savingId = puzzleId, saveFailed = false) }
        viewModelScope.launch {
            val draft = drafts.get(puzzleId)
            val savedId = if (draft != null) setAvatarDrawing(draft).data else puzzleId.takeIf { setAvatar(it) is Resource.Success }
            if (savedId != null) sessionManager.refreshProfile()
            _uiState.update {
                if (savedId != null) it.copy(savingId = null, currentPuzzleId = savedId, isDone = true)
                else it.copy(savingId = null, saveFailed = true)
            }
        }
    }

    fun dismissFailure() = _uiState.update { it.copy(saveFailed = false) }
}
