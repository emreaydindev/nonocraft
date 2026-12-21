package com.neilb.nonocraft.presentation.screens.avatar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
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
    /** The player's own puzzles first, then the ones they solved. */
    val puzzles: List<PostItem> = emptyList(),
    val currentPuzzleId: String? = null,
    /** The picture being saved. */
    val savingId: String? = null,
    val saveFailed: Boolean = false,
    /** The new picture is set: the picker closes. */
    val isDone: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && error == null && puzzles.isEmpty()
}

/** Picks the profile picture from the pictures the player may use: their own puzzles and solved ones. */
class AvatarPickerViewModel(
    private val getLibraryPage: GetLibraryPage,
    private val setAvatar: SetAvatar,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AvatarPickerUiState(currentPuzzleId = sessionManager.userProfile.value?.avatarPuzzleId))
    val uiState: StateFlow<AvatarPickerUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Android keeps one picker per Profile tab: a second opening starts fresh. */
    fun open() {
        if (!_uiState.value.isDone) return
        _uiState.update { it.copy(isDone = false) }
        load()
    }

    fun load() {
        val me = sessionManager.userProfile.value?.id
        if (me == null) {
            _uiState.update { it.copy(isLoading = false, error = ErrorCode.UNAUTHORIZED) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val own = async { getLibraryPage(LibraryList.SHARED, me, 0) }
            val solved = async { getLibraryPage(LibraryList.SOLVED, me, 0) }
            val results = listOf(own.await(), solved.await())
            val puzzles = results.flatMap { it.data?.puzzles.orEmpty() }.distinctBy { it.id }.map { it.toPostItem() }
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
            val saved = setAvatar(puzzleId) is Resource.Success
            if (saved) sessionManager.refreshProfile()
            _uiState.update {
                if (saved) it.copy(savingId = null, currentPuzzleId = puzzleId, isDone = true)
                else it.copy(savingId = null, saveFailed = true)
            }
        }
    }

    fun dismissFailure() = _uiState.update { it.copy(saveFailed = false) }
}
