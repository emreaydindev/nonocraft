package com.neilb.nonocraft.presentation.screens.profile.follow

import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.domain.model.registeredId
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.UserSummary
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.domain.use_case.profile.GetFollowList
import com.neilb.nonocraft.domain.use_case.user.SetFollowing
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FollowListUiState(
    val kind: FollowListKind = FollowListKind.FOLLOWERS,
    val users: List<UserSummary> = emptyList(),
    /** Avatars by avatar puzzle id, filled in as they load. */
    val avatars: Map<String, Avatar> = emptyMap(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    val error: ErrorCode? = null,
    /** Rows with a follow request in flight. */
    val pendingFollows: Set<String> = emptySet(),
    val showSignInPrompt: Boolean = false,
    val myUserId: String? = null,
) {
    fun avatarOf(user: UserSummary): Avatar? = user.avatarPuzzleId?.let { avatars[it] }
    /** No follow button on your own row. */
    fun showsFollow(user: UserSummary): Boolean = !user.isSelf && user.id != myUserId
}

/**
 * Who follows a player, or whom they follow, paged, with a follow button per row.
 * Reads `userId` and `kind` (`followers` / `following`) from the [SavedStateHandle].
 */
class FollowListViewModel(
    savedStateHandle: SavedStateHandle,
    private val getFollowList: GetFollowList,
    private val getAvatar: GetAvatar,
    private val setFollowing: SetFollowing,
    sessionManager: SessionManager,
    reloadSignal: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val userId: String = savedStateHandle.get<String>(USER_ID_KEY).orEmpty()
    private val kind = FollowListKind.fromName(savedStateHandle.get<String>(KIND_KEY))

    private val _uiState = MutableStateFlow(FollowListUiState(kind = kind, myUserId = sessionManager.userProfile.value?.registeredId()))
    val uiState: StateFlow<FollowListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val requestedAvatars = mutableSetOf<String>()

    init {
        viewModelScope.launch { reloadSignal.events.collect { if (_uiState.value.users.isEmpty()) reload(refresh = false) else onReturn() } }
        reload(refresh = false)
        viewModelScope.launch {
            sessionManager.userProfile.collect { user -> _uiState.update { it.copy(myUserId = user?.registeredId()) } }
        }
    }

    private fun reload(refresh: Boolean) {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = !refresh, isRefreshing = refresh, isLoadingMore = false, error = null) }
        loadJob = viewModelScope.launch {
            val result = getFollowList(userId, kind, offset = 0)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> it.copy(isLoading = false, isRefreshing = false, users = result.data!!.users, canLoadMore = result.data.hasMore)
                    is Resource.Error -> it.copy(isLoading = false, isRefreshing = false, error = if (it.users.isEmpty()) result.error.code else null)
                    is Resource.Loading -> it
                }
            }
            loadAvatars()
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        reload(refresh = true)
    }

    /** Back from a profile: a follow, unfollow or block there shows here. */
    fun onReturn() {
        val state = _uiState.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore || state.pendingFollows.isNotEmpty()) return
        val loaded = state.users.size
        loadJob = viewModelScope.launch {
            val page = (getFollowList(userId, kind, offset = 0) as? Resource.Success)?.data ?: return@launch
            ensureActive()
            _uiState.update {
                val ids = page.users.map { u -> u.id }.toSet()
                it.copy(
                    users = if (page.hasMore) page.users + it.users.filterNot { u -> u.id in ids } else page.users,
                    canLoadMore = page.hasMore && (it.canLoadMore || loaded <= page.users.size),
                )
            }
            loadAvatars()
        }
    }

    fun retry() = reload(refresh = false)

    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore || state.isLoading || state.isRefreshing || state.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        loadJob = viewModelScope.launch {
            val result = getFollowList(userId, kind, offset = state.users.size)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> it.copy(
                        isLoadingMore = false,
                        users = (it.users + result.data!!.users).distinctBy { u -> u.id },
                        canLoadMore = result.data.hasMore,
                    )
                    is Resource.Error -> it.copy(isLoadingMore = false, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
            loadAvatars()
        }
    }

    private fun loadAvatars() {
        val missing = _uiState.value.users.mapNotNull { it.avatarPuzzleId }.filter { requestedAvatars.add(it) }
        missing.forEach { puzzleId ->
            viewModelScope.launch {
                val result = getAvatar(puzzleId)
                if (result is Resource.Success) _uiState.update { it.copy(avatars = it.avatars + (puzzleId to result.data!!)) }
            }
        }
    }

    /** Follows or unfollows the row's user at once; a refusal puts it back. */
    fun toggleFollow(targetId: String) {
        val state = _uiState.value
        val user = state.users.firstOrNull { it.id == targetId } ?: return
        if (targetId in state.pendingFollows || !state.showsFollow(user)) return
        if (state.myUserId == null) {
            _uiState.update { it.copy(showSignInPrompt = true) }
            return
        }
        val follow = !user.isFollowing
        setRow(targetId, follow, pending = true)
        viewModelScope.launch {
            val result = setFollowing(targetId, follow)
            if (result is Resource.Error) {
                setRow(targetId, !follow, pending = false)
                if (result.error.code == ErrorCode.UNAUTHORIZED) _uiState.update { it.copy(showSignInPrompt = true) }
            } else {
                setRow(targetId, follow, pending = false)
            }
        }
    }

    private fun setRow(targetId: String, following: Boolean, pending: Boolean) {
        _uiState.update { s ->
            s.copy(
                users = s.users.map { if (it.id == targetId) it.copy(isFollowing = following) else it },
                pendingFollows = if (pending) s.pendingFollows + targetId else s.pendingFollows - targetId,
            )
        }
    }

    fun dismissSignInPrompt() = _uiState.update { it.copy(showSignInPrompt = false) }

    companion object {
        const val USER_ID_KEY = "userId"
        const val KIND_KEY = "kind"
    }
}
