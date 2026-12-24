package com.neilb.nonocraft.presentation.screens.profile

import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle
import com.neilb.nonocraft.domain.model.registeredId
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.PublicProfile
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.repository.SocialRepository
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.domain.use_case.profile.GetUserProfile
import com.neilb.nonocraft.domain.use_case.profile.GetUserPuzzles
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetFollowing
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.mapper.toPostItem
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.screens.dashboard.feed.toDownloadNotice
import com.neilb.nonocraft.domain.use_case.offline.DownloadPuzzle
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val userId: String = "",
    val profile: PublicProfile? = null,
    /** The avatar puzzle drawn as pixels; null shows the initial. */
    val avatar: Avatar? = null,
    /** First load (full-screen spinner). */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    /** The profile itself failed to load. */
    val error: ErrorCode? = null,
    val posts: List<PostItem> = emptyList(),
    /** A follow / unfollow of this user is in flight. */
    val isFollowPending: Boolean = false,
    val activeCommentPostId: String? = null,
    val activeMenuPostId: String? = null,
    val activePlaylistPostId: String? = null,
    /** A guest tried to like, follow or report: show the sign-in prompt. */
    val showSignInPrompt: Boolean = false,
    val notice: FeedNotice? = null,
    val myUserId: String? = null,
) {
    val isOwnProfile: Boolean get() = profile?.isSelf == true || (myUserId != null && myUserId == userId)
    /** The caller blocked this user: no puzzles, an Unblock button instead of Follow. */
    val isBlocked: Boolean get() = profile?.isBlocked == true
    /** A blocked player's picture and bio are hidden too. */
    val visibleAvatar: Avatar? get() = avatar.takeUnless { isBlocked }
    val showsFollowButton: Boolean get() = profile != null && !isOwnProfile && !isBlocked
}

/**
 * A player's public profile: header with stats and follow state, their published puzzles (paged, liked and
 * followed through the same use cases as the feed). Reads `userId` from the [SavedStateHandle].
 */
class ProfileViewModel(
    savedStateHandle: SavedStateHandle,
    private val getUserProfile: GetUserProfile,
    private val getUserPuzzles: GetUserPuzzles,
    private val getAvatar: GetAvatar,
    private val toggleLikeUseCase: ToggleLike,
    private val setFollowing: SetFollowing,
    private val reportContent: ReportContent,
    private val setBlocked: SetBlocked,
    private val sessionManager: SessionManager,
    socialRepository: SocialRepository,
    private val downloadPuzzleUseCase: DownloadPuzzle,
    private val setAvatar: SetAvatar,
    private val deletePuzzle: DeletePuzzle,
    reloadSignal: ReloadSignal = ReloadSignal(),
) : ViewModel() {

    private val userId: String = savedStateHandle.get<String>(USER_ID_KEY).orEmpty()

    private val _uiState = MutableStateFlow(ProfileUiState(userId = userId, myUserId = sessionManager.userProfile.value?.registeredId()))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val pendingLikes = mutableSetOf<String>()

    init {
        viewModelScope.launch { reloadSignal.events.collect { if (userId.isNotEmpty()) reload(refresh = _uiState.value.profile != null) } }
        reload(refresh = false)
        viewModelScope.launch {
            // Solved from here: the card shows the picture at once.
            sessionManager.solvedPuzzleIds.collect { solved ->
                if (solved.isNotEmpty()) _uiState.update { s -> s.copy(posts = s.posts.map { if (it.id in solved) it.copy(isSolved = true) else it }) }
            }
        }
        viewModelScope.launch {
            // Posting or deleting in the comments sheet moves the card's count.
            socialRepository.commentCountChanges.collect { change ->
                updatePost(change.puzzleId) { it.copy(comments = (it.comments + change.delta).coerceAtLeast(0)) }
            }
        }
        viewModelScope.launch {
            sessionManager.userProfile.collect { user -> _uiState.update { it.copy(myUserId = user?.registeredId()) } }
        }
        viewModelScope.launch {
            // A block from a comments sheet on this screen hides the user's puzzles at once.
            socialRepository.blockedUserIds.collect { blocked ->
                if (userId in blocked) _uiState.update { s -> s.copy(posts = emptyList(), canLoadMore = false, profile = s.profile?.copy(isBlocked = true)) }
            }
        }
    }

    private fun reload(refresh: Boolean) {
        if (userId.isEmpty()) {
            _uiState.update { it.copy(isLoading = false, error = ErrorCode.NOT_FOUND) }
            return
        }
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = !refresh, isRefreshing = refresh, isLoadingMore = false, error = null) }
        loadJob = viewModelScope.launch {
            val profileCall = async { getUserProfile(userId) }
            val postsCall = async { getUserPuzzles(userId, offset = 0) }
            val profileResult = profileCall.await()
            val postsResult = postsCall.await()
            ensureActive()
            when (profileResult) {
                is Resource.Success -> {
                    val profile = profileResult.data!!
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            profile = profile,
                            posts = if (profile.isBlocked) emptyList() else (postsResult.data?.puzzles.orEmpty().map { p -> p.toPostItem() }),
                            canLoadMore = !profile.isBlocked && postsResult.data?.hasMore == true,
                        )
                    }
                    loadAvatar(profile.avatarPuzzleId)
                }
                is Resource.Error -> _uiState.update {
                    // A failed refresh keeps what is on screen.
                    it.copy(isLoading = false, isRefreshing = false, error = if (it.profile == null) profileResult.error.code else null)
                }
                is Resource.Loading -> {}
            }
        }
    }

    private fun loadAvatar(puzzleId: String?) {
        if (puzzleId == null) {
            _uiState.update { it.copy(avatar = null) }
            return
        }
        viewModelScope.launch {
            val result = getAvatar(puzzleId)
            if (result is Resource.Success) _uiState.update { it.copy(avatar = result.data) }
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        reload(refresh = true)
    }

    fun retry() = reload(refresh = false)

    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore || state.isLoading || state.isRefreshing || state.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        loadJob = viewModelScope.launch {
            val result = getUserPuzzles(userId, offset = state.posts.size)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> it.copy(
                        isLoadingMore = false,
                        posts = (it.posts + result.data!!.puzzles.map { p -> p.toPostItem() }).distinctBy { p -> p.id },
                        canLoadMore = result.data.hasMore,
                    )
                    is Resource.Error -> it.copy(isLoadingMore = false, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
        }
    }

    /** Follows or unfollows this user: the button and the follower count flip at once, back if the server refuses. */
    fun toggleFollow() {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (!state.showsFollowButton || state.isFollowPending || !signedIn()) return
        val follow = !profile.isFollowing
        applyFollow(follow, pending = true)
        viewModelScope.launch {
            val result = setFollowing(userId, follow)
            if (result is Resource.Error) {
                applyFollow(!follow, pending = false)
                if (result.error.code == ErrorCode.UNAUTHORIZED) _uiState.update { it.copy(showSignInPrompt = true) }
                else _uiState.update { it.copy(notice = FeedNotice.FAILED) }
            } else {
                _uiState.update { it.copy(isFollowPending = false) }
            }
        }
    }

    private fun applyFollow(follow: Boolean, pending: Boolean) {
        _uiState.update { s ->
            val p = s.profile ?: return@update s
            if (p.isFollowing == follow) return@update s.copy(isFollowPending = pending)
            s.copy(
                isFollowPending = pending,
                profile = p.copy(isFollowing = follow, followersCount = (p.followersCount + if (follow) 1 else -1).coerceAtLeast(0)),
                posts = s.posts.map { it.copy(isFollowed = follow) },
            )
        }
    }

    /** Unblocks this user (the Unblock button on a blocked profile) and loads their puzzles again. */
    fun unblock() {
        if (!signedIn()) return
        viewModelScope.launch {
            val result = setBlocked(userId, blocked = false)
            if (result is Resource.Success) reload(refresh = true)
            else _uiState.update { it.copy(notice = FeedNotice.FAILED) }
        }
    }

    fun handlePostAction(action: PostAction) {
        when (action) {
            is PostAction.LikeClick -> toggleLike(action.postId)
            is PostAction.CommentClick -> openComments(action.postId)
            is PostAction.MoreClick -> openMenu(action.postId)
            is PostAction.FollowClick -> toggleFollow()
            else -> {}
        }
    }

    /** Likes or unlikes at once; the server's answer wins, a failure puts it back. */
    fun toggleLike(postId: String) {
        val post = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
        if (!signedIn() || postId in pendingLikes) return
        pendingLikes += postId
        val liked = !post.isLiked
        updatePost(postId) { it.copy(isLiked = liked, likes = (it.likes + if (liked) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            val result = toggleLikeUseCase(postId)
            pendingLikes -= postId
            when (result) {
                is Resource.Success -> result.data?.let { r -> updatePost(postId) { it.copy(isLiked = r.isLiked, likes = r.likeCount) } }
                is Resource.Error -> {
                    updatePost(postId) { it.copy(isLiked = post.isLiked, likes = post.likes) }
                    if (result.error.code == ErrorCode.UNAUTHORIZED) _uiState.update { it.copy(showSignInPrompt = true) }
                }
                is Resource.Loading -> {}
            }
        }
    }

    private fun updatePost(postId: String, change: (PostItem) -> PostItem) {
        _uiState.update { state -> state.copy(posts = state.posts.map { if (it.id == postId) change(it) else it }) }
    }

    private fun signedIn(): Boolean {
        if (_uiState.value.myUserId != null) return true
        _uiState.update { it.copy(showSignInPrompt = true) }
        return false
    }

    fun dismissSignInPrompt() = _uiState.update { it.copy(showSignInPrompt = false) }

    fun openComments(postId: String) = _uiState.update { it.copy(activeCommentPostId = postId) }

    fun closeComments() = _uiState.update { it.copy(activeCommentPostId = null) }

    fun openMenu(postId: String) = _uiState.update { it.copy(activeMenuPostId = postId) }

    fun closeMenu() = _uiState.update { it.copy(activeMenuPostId = null) }

    fun openPlaylistDialog() {
        val currentPostId = _uiState.value.activeMenuPostId ?: return
        _uiState.update { it.copy(activeMenuPostId = null) }
        if (!signedIn()) return
        _uiState.update { it.copy(activePlaylistPostId = currentPostId) }
    }

    fun closePlaylistDialog() = _uiState.update { it.copy(activePlaylistPostId = null) }

    /** Reports the puzzle whose menu is open. */
    fun reportPost(postId: String, reason: ReportReason) {
        _uiState.update { it.copy(activeMenuPostId = null) }
        if (!signedIn()) return
        viewModelScope.launch {
            val result = reportContent(ReportTarget.PUZZLE, postId, reason)
            _uiState.update { it.copy(notice = if (result is Resource.Success) FeedNotice.REPORTED else FeedNotice.FAILED) }
        }
    }

    /** Blocks this user (from a post menu); their puzzles leave the screen through the blocked set. */
    fun blockUser() {
        _uiState.update { it.copy(activeMenuPostId = null) }
        if (_uiState.value.isOwnProfile || !signedIn()) return
        viewModelScope.launch {
            val result = setBlocked(userId, blocked = true)
            _uiState.update {
                if (result is Resource.Success) {
                    it.copy(notice = FeedNotice.BLOCKED, profile = it.profile?.copy(isBlocked = true, isFollowing = false), posts = emptyList(), canLoadMore = false)
                } else {
                    it.copy(notice = FeedNotice.FAILED)
                }
            }
            // The server drops follows both ways on a block: fetch the real counts.
            if (result is Resource.Success) reload(refresh = true)
        }
    }

    /** Deletes the player's own puzzle; the card leaves the list once the server agreed. */
    fun deletePost(postId: String) {
        closeMenu()
        viewModelScope.launch {
            val result = deletePuzzle(postId)
            _uiState.update {
                if (result is Resource.Success) it.copy(posts = it.posts.filterNot { p -> p.id == postId }, notice = FeedNotice.DELETED)
                else it.copy(notice = FeedNotice.FAILED)
            }
            if (result is Resource.Success) refresh()
        }
    }

    /** Makes a solved puzzle or one of the player's own their avatar. */
    fun useAsAvatar(postId: String) {
        closeMenu()
        viewModelScope.launch {
            val result = setAvatar(postId)
            _uiState.update { it.copy(notice = if (result is Resource.Success) FeedNotice.AVATAR_SET else FeedNotice.FAILED) }
            if (result is Resource.Success) {
                sessionManager.refreshProfile()
                if (_uiState.value.isOwnProfile) reload(refresh = true)
            }
        }
    }

    fun dismissNotice() = _uiState.update { it.copy(notice = null) }

    /** Keeps the puzzle for offline play (D§6). */
    fun downloadPuzzle(postId: String) {
        _uiState.update { it.copy(activeMenuPostId = null) }
        viewModelScope.launch {
            val result = downloadPuzzleUseCase(postId)
            _uiState.update { it.copy(notice = result.toDownloadNotice()) }
        }
    }

    companion object {
        const val USER_ID_KEY = "userId"
    }
}
