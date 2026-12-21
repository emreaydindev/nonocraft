package com.neilb.nonocraft.presentation.screens.settings.subscreens.blocked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.BlockedUser
import com.neilb.nonocraft.domain.use_case.social.GetBlockedUsers
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BlockedUsersUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    /** The first page failed. */
    val error: ErrorCode? = null,
    val users: List<BlockedUser> = emptyList(),
    /** Users with an unblock in flight. */
    val pending: Set<String> = emptySet(),
    /** The last unblock failed. */
    val actionFailed: Boolean = false,
)

/** Settings › Blocked users (D§12): everyone the player blocked, with Unblock. */
class BlockedUsersViewModel(
    private val getBlockedUsers: GetBlockedUsers,
    private val setBlocked: SetBlocked,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BlockedUsersUiState())
    val uiState: StateFlow<BlockedUsersUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = getBlockedUsers(offset = 0)
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty()
                        it.copy(isLoading = false, users = page, canLoadMore = page.size >= GetBlockedUsers.PAGE_SIZE)
                    }
                    is Resource.Error -> it.copy(isLoading = false, error = result.error.code)
                    is Resource.Loading -> it
                }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore || state.isLoading || state.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            val page = getBlockedUsers(offset = state.users.size).data.orEmpty()
            _uiState.update {
                it.copy(
                    isLoadingMore = false,
                    users = (it.users + page).distinctBy { u -> u.id },
                    canLoadMore = page.size >= GetBlockedUsers.PAGE_SIZE,
                )
            }
        }
    }

    fun unblock(userId: String) {
        if (userId in _uiState.value.pending) return
        _uiState.update { it.copy(pending = it.pending + userId) }
        viewModelScope.launch {
            val done = setBlocked(userId, blocked = false) is Resource.Success
            _uiState.update {
                it.copy(
                    pending = it.pending - userId,
                    users = if (done) it.users.filterNot { u -> u.id == userId } else it.users,
                    actionFailed = !done,
                )
            }
        }
    }

    fun dismissActionFailed() = _uiState.update { it.copy(actionFailed = false) }
}
