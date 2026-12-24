package com.neilb.nonocraft.presentation.screens.dashboard.feed

import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.combine
import com.neilb.nonocraft.domain.use_case.config.ObserveRemoteConfig
import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle
import com.neilb.nonocraft.domain.model.registeredId
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.use_case.offline.DownloadPuzzle
import com.neilb.nonocraft.domain.model.AdFrequency
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.FeedKind
import com.neilb.nonocraft.domain.model.FeedRange
import com.neilb.nonocraft.domain.use_case.feed.GetFeed
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetFollowing
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.repository.SocialRepository
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.mapper.toPostItem
import com.neilb.nonocraft.presentation.model.PostItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUiState(
    val selectedTab: FeedTab = FeedTab.FEATURED,
    val selectedTimeRange: TimeRange = TimeRange.ALL_TIME,
    val showTimeRangeDropdown: Boolean = false,
    /** Only drawings made and coloured by hand; works on every tab. */
    val handDrawnOnly: Boolean = false,
    /** First page of the tab/range is loading (full-screen spinner). */
    val isLoading: Boolean = false,
    /** Pull to refresh is running; the list stays visible. */
    val isRefreshing: Boolean = false,
    /** The next page is loading (spinner at the end of the list). */
    val isLoadingMore: Boolean = false,
    /** The last page was full, so there may be more. */
    val canLoadMore: Boolean = false,
    val error: ErrorCode? = null,
    val posts: List<PostItem> = emptyList(),
    /** Puzzle whose comments sheet is open (the sheet has its own CommentsViewModel). */
    val activeCommentPostId: String? = null,
    val activeMenuPostId: String? = null,
    val activePlaylistPostId: String? = null,
    /** Native ads in the list (D§11): free players only. */
    val showsNativeAds: Boolean = false,
    /** Signed-in player's id; their own posts get no follow button. */
    val myUserId: String? = null,
    /** A guest tried to like or follow: show the sign-in prompt. */
    val showSignInPrompt: Boolean = false,
    /** One-off result of a report or block from the post menu. */
    val notice: FeedNotice? = null,
) {
    /** Follow button on [post]: not in Following, not on your own posts, not on posts without a creator id. */
    fun showsFollow(post: PostItem): Boolean =
        selectedTab != FeedTab.FOLLOWING && post.authorId != null && post.authorId != myUserId

    /** Posts with a native ad slot after every 8th post (none for Pro); the lists render these. */
    val entries: List<FeedEntry>
        get() {
            if (!showsNativeAds) return posts.map { FeedEntry.Post(it) }
            val out = ArrayList<FeedEntry>(posts.size + posts.size / AdFrequency.NATIVE_AD_EVERY_N_POSTS)
            posts.forEachIndexed { i, post ->
                out += FeedEntry.Post(post)
                if ((i + 1) % AdFrequency.NATIVE_AD_EVERY_N_POSTS == 0) out += FeedEntry.NativeAd(slot = (i + 1) / AdFrequency.NATIVE_AD_EVERY_N_POSTS)
            }
            return out
        }
}

sealed interface FeedEntry {
    val key: String

    data class Post(val post: PostItem) : FeedEntry {
        override val key: String get() = post.id
    }

    /** "Sponsored / Sponsorlu"; [slot] 1, 2, … keeps each ad's identity stable while scrolling. */
    data class NativeAd(val slot: Int) : FeedEntry {
        override val key: String get() = "ad-$slot"
    }
}

enum class FeedTab { FEATURED, LATEST, FOLLOWING, MOST_LIKED }

enum class TimeRange { TODAY, WEEK, MONTH, ALL_TIME }

enum class FeedNotice {
    REPORTED, BLOCKED, FAILED, AVATAR_SET, DELETED,

    /** Offline downloads (D§6): saved, at the limit (200), Pro only (the screen opens the paywall), or the fetch failed. */
    DOWNLOADED, DOWNLOAD_PRO, DOWNLOAD_LIMIT, DOWNLOAD_FAILED,
}

/** The notice for a [DownloadPuzzle] answer. */
fun Resource<*>.toDownloadNotice(): FeedNotice = when {
    this is Resource.Success -> FeedNotice.DOWNLOADED
    error?.code == ErrorCode.PREMIUM_REQUIRED -> FeedNotice.DOWNLOAD_PRO
    error?.code == ErrorCode.DOWNLOAD_LIMIT -> FeedNotice.DOWNLOAD_LIMIT
    else -> FeedNotice.DOWNLOAD_FAILED
}

class FeedViewModel(
    private val getFeed: GetFeed,
    private val toggleLikeUseCase: ToggleLike,
    private val setFollowing: SetFollowing,
    private val sessionManager: SessionManager,
    private val observeEntitlement: ObserveEntitlement,
    private val reportContent: ReportContent,
    private val setBlocked: SetBlocked,
    socialRepository: SocialRepository,
    private val downloadPuzzleUseCase: DownloadPuzzle,
    private val setAvatar: SetAvatar,
    private val deletePuzzle: DeletePuzzle,
    reloadSignal: ReloadSignal = ReloadSignal(),
    private val observeRemoteConfig: ObserveRemoteConfig? = null,
) : ViewModel() {

    // Start with the signed-in id so the profile collector's first value doesn't load the feed twice.
    private val _uiState = MutableStateFlow(FeedUiState(myUserId = sessionManager.userProfile.value?.registeredId()))
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    /** The first-page or next-page request in flight; a new tab or range cancels it. */
    private var loadJob: Job? = null
    /** Posts with a like request in flight; taps on them wait for the answer. */
    private val pendingLikes = mutableSetOf<String>()
    /** Creators with a follow request in flight. */
    private val pendingFollows = mutableSetOf<String>()

    init {
        viewModelScope.launch { reloadSignal.events.collect { if (_uiState.value.posts.isEmpty()) reload(LoadKind.INITIAL) } }
        reload(LoadKind.INITIAL)
        viewModelScope.launch {
            // Solved from here: the card shows the picture at once.
            sessionManager.solvedPuzzleIds.collect { solved ->
                if (solved.isNotEmpty()) _uiState.update { s -> s.copy(posts = s.posts.map { if (it.id in solved) it.copy(isSolved = true) else it }) }
            }
        }
        viewModelScope.launch {
            combine(observeEntitlement.isPro, observeRemoteConfig?.invoke() ?: flowOf(null)) { isPro, config -> !isPro && config?.adsEnabled != false }
                .collect { shows -> _uiState.update { it.copy(showsNativeAds = shows) } }
        }
        viewModelScope.launch {
            // The community switch was flipped while the app is open.
            observeRemoteConfig?.invoke()?.map { it.socialEnabled }?.distinctUntilChanged()?.drop(1)?.collect { reload(LoadKind.INITIAL) }
        }
        viewModelScope.launch {
            // A block (from the post menu or a comments sheet) drops that creator's posts at once.
            socialRepository.blockedUserIds.collect { blocked ->
                if (blocked.isNotEmpty()) _uiState.update { s -> s.copy(posts = s.posts.filterNot { it.authorId in blocked }) }
            }
        }
        viewModelScope.launch {
            // Posting or deleting in the comments sheet moves the card's count.
            socialRepository.commentCountChanges.collect { change ->
                updatePost(change.puzzleId) { it.copy(comments = (it.comments + change.delta).coerceAtLeast(0)) }
            }
        }
        viewModelScope.launch {
            sessionManager.userProfile.collect { user ->
                val changed = _uiState.value.myUserId != user?.registeredId()
                _uiState.update { it.copy(myUserId = user?.registeredId()) }
                // Signing in or out changes every isLiked / isFollowing (and Following itself).
                if (changed && _uiState.value.posts.isNotEmpty()) reload(LoadKind.REFRESH)
            }
        }
    }

    private enum class LoadKind { INITIAL, REFRESH }

    /** Loads the first page of the selected tab and range. */
    private fun reload(kind: LoadKind) {
        loadJob?.cancel()
        if (observeRemoteConfig?.invoke()?.value?.socialEnabled == false) {
            _uiState.update { it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, canLoadMore = false, posts = emptyList(), error = ErrorCode.SOCIAL_OFF) }
            return
        }
        _uiState.update {
            it.copy(
                isLoading = kind == LoadKind.INITIAL,
                isRefreshing = kind == LoadKind.REFRESH,
                isLoadingMore = false,
                error = null,
                posts = if (kind == LoadKind.INITIAL) emptyList() else it.posts,
            )
        }
        val state = _uiState.value
        loadJob = viewModelScope.launch {
            val result = getFeed(state.selectedTab.toKind(), state.selectedTimeRange.toRange(), offset = 0, handDrawnOnly = state.handDrawnOnly)
            // A newer tab or range cancelled this request: its answer (even a mapped error) must not land.
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty()
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            posts = page.map { p -> p.toPostItem() }.distinctBy { p -> p.id },
                            canLoadMore = page.size >= GetFeed.PAGE_SIZE,
                        )
                    }
                    // A failed refresh keeps the list; a failed first load shows the error.
                    is Resource.Error -> it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (kind == LoadKind.INITIAL || it.posts.isEmpty()) result.error.code else null,
                        canLoadMore = false,
                    )
                    is Resource.Loading -> it
                }
            }
        }
    }

    /** Pull to refresh. */
    fun refresh() {
        if (_uiState.value.isRefreshing) return
        reload(LoadKind.REFRESH)
    }

    /** Next page; the lists call this when the last posts come on screen. */
    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore || state.isLoading || state.isRefreshing || state.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        loadJob = viewModelScope.launch {
            val result = getFeed(state.selectedTab.toKind(), state.selectedTimeRange.toRange(), offset = state.posts.size, handDrawnOnly = state.handDrawnOnly)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty()
                        it.copy(
                            isLoadingMore = false,
                            // A post can move a page down between requests; keep one copy.
                            posts = (it.posts + page.map { p -> p.toPostItem() }).distinctBy { p -> p.id },
                            canLoadMore = page.size >= GetFeed.PAGE_SIZE,
                        )
                    }
                    // Stop paging until the next refresh instead of retrying in a loop.
                    is Resource.Error -> it.copy(isLoadingMore = false, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
        }
    }


    fun handlePostAction(action: PostAction) {
        when (action) {
            is PostAction.LikeClick -> toggleLike(action.postId)
            is PostAction.CommentClick -> openComments(action.postId)
            is PostAction.MoreClick -> openMenu(action.postId)
            is PostAction.FollowClick -> toggleFollow(action.postId)
            else -> {}
        }
    }

    fun selectTab(tab: FeedTab) {
        val currentState = _uiState.value
        val supportsTimeRange = tab == FeedTab.LATEST || tab == FeedTab.MOST_LIKED
        if (tab == currentState.selectedTab && supportsTimeRange) {
            _uiState.update { it.copy(showTimeRangeDropdown = !it.showTimeRangeDropdown) }
        } else if (tab != currentState.selectedTab) {
            _uiState.update { it.copy(selectedTab = tab, showTimeRangeDropdown = false) }
            reload(LoadKind.INITIAL)
        }
    }

    fun selectTimeRange(range: TimeRange) {
        val changed = range != _uiState.value.selectedTimeRange
        _uiState.update { it.copy(selectedTimeRange = range, showTimeRangeDropdown = false) }
        if (changed) reload(LoadKind.INITIAL)
    }

    fun toggleHandDrawn() {
        _uiState.update { it.copy(handDrawnOnly = !it.handDrawnOnly, showTimeRangeDropdown = false) }
        reload(LoadKind.INITIAL)
    }

    fun dismissTimeRangeDropdown() {
        _uiState.update { it.copy(showTimeRangeDropdown = false) }
    }

    fun dismissSignInPrompt() {
        _uiState.update { it.copy(showSignInPrompt = false) }
    }

    /** Follows or unfollows the post's creator: every post of theirs flips at once, back again if the server refuses. */
    fun toggleFollow(postId: String) {
        val post = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
        val authorId = post.authorId ?: return
        if (!signedIn() || authorId in pendingFollows) return
        val follow = !post.isFollowed
        pendingFollows += authorId
        setFollowed(authorId, follow)
        viewModelScope.launch {
            val result = setFollowing(authorId, follow)
            pendingFollows -= authorId
            if (result is Resource.Error) {
                setFollowed(authorId, !follow)
                if (result.error.code == ErrorCode.UNAUTHORIZED) _uiState.update { it.copy(showSignInPrompt = true) }
            }
        }
    }

    private fun setFollowed(authorId: String, followed: Boolean) {
        _uiState.update { state ->
            state.copy(posts = state.posts.map { if (it.authorId == authorId) it.copy(isFollowed = followed) else it })
        }
    }

    /** Likes or unlikes at once; the server's answer (state and count) wins, a failure puts it back. */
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

    /** Guests can't like or follow: prompt to sign in instead. */
    private fun signedIn(): Boolean {
        if (_uiState.value.myUserId != null) return true
        _uiState.update { it.copy(showSignInPrompt = true) }
        return false
    }

    fun openComments(postId: String) {
        _uiState.update { it.copy(activeCommentPostId = postId) }
    }

    fun closeComments() {
        _uiState.update { it.copy(activeCommentPostId = null) }
    }

    fun openMenu(postId: String) {
        _uiState.update { it.copy(activeMenuPostId = postId) }
    }

    fun closeMenu() {
        _uiState.update { it.copy(activeMenuPostId = null) }
    }

    /** Opens the add-to-playlist picker (its own AddToPlaylistViewModel) for the post whose menu is open. */
    fun openPlaylistDialog() {
        val currentPostId = _uiState.value.activeMenuPostId
        if (currentPostId != null) {
            if (!signedIn()) {
                _uiState.update { it.copy(activeMenuPostId = null) }
                return
            }
            _uiState.update { it.copy(activeMenuPostId = null, activePlaylistPostId = currentPostId) }
        }
    }

    fun closePlaylistDialog() {
        _uiState.update { it.copy(activePlaylistPostId = null) }
    }

    /** Reports the post whose menu is open; the menu closes. */
    fun reportPost(postId: String, reason: ReportReason) {
        _uiState.update { it.copy(activeMenuPostId = null) }
        if (!signedIn()) return
        viewModelScope.launch {
            val result = reportContent(ReportTarget.PUZZLE, postId, reason)
            _uiState.update { it.copy(notice = if (result is Resource.Success) FeedNotice.REPORTED else FeedNotice.FAILED) }
        }
    }

    /** Blocks the post's creator (not yourself); their posts leave the list through the blocked set. */
    fun blockAuthor(postId: String) {
        _uiState.update { it.copy(activeMenuPostId = null) }
        val authorId = _uiState.value.posts.firstOrNull { it.id == postId }?.authorId ?: return
        if (authorId == _uiState.value.myUserId || !signedIn()) return
        viewModelScope.launch {
            val result = setBlocked(authorId, blocked = true)
            _uiState.update { it.copy(notice = if (result is Resource.Success) FeedNotice.BLOCKED else FeedNotice.FAILED) }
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
        }
    }

    /** Makes a solved puzzle or one of the player's own their avatar. */
    fun useAsAvatar(postId: String) {
        closeMenu()
        viewModelScope.launch {
            val result = setAvatar(postId)
            _uiState.update { it.copy(notice = if (result is Resource.Success) FeedNotice.AVATAR_SET else FeedNotice.FAILED) }
            if (result is Resource.Success) sessionManager.refreshProfile()
        }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    /** Keeps the puzzle for offline play (D§6). */
    fun downloadPuzzle(postId: String) {
        closeMenu()
        viewModelScope.launch {
            val result = downloadPuzzleUseCase(postId)
            _uiState.update { it.copy(notice = result.toDownloadNotice()) }
        }
    }

}

private fun FeedTab.toKind(): FeedKind = when (this) {
    FeedTab.FEATURED -> FeedKind.FEATURED
    FeedTab.LATEST -> FeedKind.LATEST
    FeedTab.FOLLOWING -> FeedKind.FOLLOWING
    FeedTab.MOST_LIKED -> FeedKind.MOST_LIKED
}

private fun TimeRange.toRange(): FeedRange = when (this) {
    TimeRange.TODAY -> FeedRange.TODAY
    TimeRange.WEEK -> FeedRange.WEEK
    TimeRange.MONTH -> FeedRange.MONTH
    TimeRange.ALL_TIME -> FeedRange.ALL
}
