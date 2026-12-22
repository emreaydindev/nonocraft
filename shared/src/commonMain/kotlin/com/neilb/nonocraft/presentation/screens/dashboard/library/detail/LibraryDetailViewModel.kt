package com.neilb.nonocraft.presentation.screens.dashboard.library.detail

import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle
import com.neilb.nonocraft.domain.model.registeredId
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import com.neilb.nonocraft.domain.repository.SocialRepository
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.playlist.DeletePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylistPuzzles
import com.neilb.nonocraft.domain.use_case.playlist.RenamePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.SetPuzzleInPlaylist
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.mapper.hexToArgb
import com.neilb.nonocraft.presentation.mapper.toPostItem
import com.neilb.nonocraft.presentation.model.Difficulty
import com.neilb.nonocraft.presentation.model.PostItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import com.neilb.nonocraft.domain.use_case.offline.DownloadPuzzle
import com.neilb.nonocraft.domain.use_case.offline.ObserveDownloads
import com.neilb.nonocraft.domain.use_case.offline.OfflineAllowance
import com.neilb.nonocraft.domain.use_case.offline.RemoveDownload
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.screens.dashboard.feed.toDownloadNotice
import kotlinx.coroutines.launch

/** Which library list this is; the UI shows the localized title. */
enum class LibraryCategory { LIKED, DOWNLOADED, SHARED, DRAFTS, COMPLETED, DAILIES, PLAYLIST }

data class LibraryDetailUiState(
    val category: LibraryCategory = LibraryCategory.PLAYLIST,
    /** The user's own playlist name when [category] is [LibraryCategory.PLAYLIST] and it is known. */
    val playlistName: String? = null,
    val posts: List<PostItem> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    /** The first page failed (or [ErrorCode.UNAUTHORIZED] for a guest on a list that needs an account). */
    val error: ErrorCode? = null,
    val activeCommentPostId: String? = null,
    val activeMenuPostId: String? = null,
    val activePlaylistPostId: String? = null,
    /** The playlist was deleted here or elsewhere: the screen closes. */
    val isPlaylistGone: Boolean = false,
    /** A rename, delete or remove failed. */
    val playlistActionFailed: Boolean = false,
    /** Downloaded: manual downloads against the plan's limit (D§6: free 10, Pro 200); auto levels apart. */
    val manualDownloads: Int = 0,
    val downloadLimit: Int = 0,
    val autoDownloads: Int = 0,
    /** Offline results waiting for a connection. */
    val pendingResults: Int = 0,
    /** A download from this list's post menu finished (or hit the limit). */
    val notice: FeedNotice? = null,
    val myUserId: String? = null,
) {
    /** Downloaded puzzles: the post menu's download entry removes the download instead. */
    val isDownloads: Boolean get() = category == LibraryCategory.DOWNLOADED
    /** One of the player's playlists: rename, delete and "Remove from playlist" apply. */
    val isPlaylist: Boolean get() = category == LibraryCategory.PLAYLIST
    /** Local crafting drafts: a post opens the editor (`Route.Crafting(draftId)`), not the game. */
    val isDrafts: Boolean get() = category == LibraryCategory.DRAFTS
}

/**
 * One Library section or playlist (mobile Core MVP #10). Liked, Solved and Shared page from the server,
 * Drafts are this device's crafting drafts, Daily Journey the last 30 dailies, Downloaded the puzzles
 * kept on this device for offline play (D§6).
 */
class LibraryDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val getDailyDays: GetDailyDays,
    private val getPlaylist: GetPlaylist,
    private val getPlaylistPuzzles: GetPlaylistPuzzles,
    private val renamePlaylistUseCase: RenamePlaylist,
    private val deletePlaylistUseCase: DeletePlaylist,
    private val setPuzzleInPlaylist: SetPuzzleInPlaylist,
    private val playlistRepository: PlaylistRepository,
    private val getLibraryPage: GetLibraryPage,
    private val toggleLikeUseCase: ToggleLike,
    private val craftDraftRepository: CraftDraftRepository,
    private val sessionManager: SessionManager,
    private val observeDownloads: ObserveDownloads,
    private val downloadPuzzleUseCase: DownloadPuzzle,
    private val removeDownload: RemoveDownload,
    private val offlineAllowance: OfflineAllowance,
    private val setAvatar: SetAvatar,
    private val deletePuzzle: DeletePuzzle,
    private val reportContent: ReportContent,
    socialRepository: SocialRepository,
) : ViewModel() {

    // Same key as the `categoryId` property of the navigation route.
    private val categoryId: String = savedStateHandle["categoryId"] ?: ""

    private val category: LibraryCategory = when (categoryId) {
        "liked" -> LibraryCategory.LIKED
        "downloaded" -> LibraryCategory.DOWNLOADED
        "shared" -> LibraryCategory.SHARED
        "drafts" -> LibraryCategory.DRAFTS
        "completed" -> LibraryCategory.COMPLETED
        "dailies" -> LibraryCategory.DAILIES
        else -> LibraryCategory.PLAYLIST
    }

    /** The server list behind [category]; null for the local and daily ones. */
    private val serverList: LibraryList? = when (category) {
        LibraryCategory.LIKED -> LibraryList.LIKED
        LibraryCategory.COMPLETED -> LibraryList.SOLVED
        LibraryCategory.SHARED -> LibraryList.SHARED
        else -> null
    }

    private val _uiState = MutableStateFlow(LibraryDetailUiState(category = category, myUserId = sessionManager.userProfile.value?.registeredId()))
    val uiState: StateFlow<LibraryDetailUiState> = _uiState.asStateFlow()

    private var pageJob: Job? = null
    private val pendingLikes = mutableSetOf<String>()

    init {
        when (category) {
            LibraryCategory.DAILIES -> loadDailies()
            LibraryCategory.PLAYLIST -> startPlaylist()
            LibraryCategory.DRAFTS -> observeDrafts()
            LibraryCategory.DOWNLOADED -> observeDownloaded()
            else -> refresh()
        }
        viewModelScope.launch {
            // Solved from here: the card shows the picture at once.
            sessionManager.solvedPuzzleIds.collect { solved ->
                if (solved.isNotEmpty()) _uiState.update { s -> s.copy(posts = s.posts.map { if (it.id in solved) it.copy(isSolved = true) else it }) }
            }
        }
        viewModelScope.launch {
            sessionManager.userProfile.collect { user -> _uiState.update { it.copy(myUserId = user?.registeredId()) } }
        }
        viewModelScope.launch {
            // Posting or deleting in the comments sheet moves the card's count.
            socialRepository.commentCountChanges.collect { change ->
                updatePost(change.puzzleId) { it.copy(comments = (it.comments + change.delta).coerceAtLeast(0)) }
            }
        }
    }

    /** Lists that come from the server and can be reloaded (drafts and downloads follow the device). */
    private val isRemote: Boolean get() = category == LibraryCategory.PLAYLIST || serverList != null

    /**
     * Back on screen (a puzzle solved, liked or published meanwhile): the first page is fetched quietly and
     * merged in front, so the pages below it and the scroll position stay.
     */
    fun onReturn() {
        val state = _uiState.value
        if (category == LibraryCategory.DAILIES && !state.isLoading) return loadDailies()
        if (!isRemote || state.isLoading || state.isRefreshing || state.isLoadingMore) return
        if (state.posts.isEmpty()) return refresh()
        pageJob = viewModelScope.launch {
            val page = (loadPage(offset = 0) as? Resource.Success)?.data ?: return@launch
            ensureActive()
            val first = page.puzzles.map { p -> p.toPostItem() }
            val ids = first.map { p -> p.id }.toSet()
            _uiState.update {
                it.copy(posts = if (page.hasMore) first + it.posts.filterNot { p -> p.id in ids } else first, canLoadMore = page.hasMore && it.canLoadMore)
            }
        }
    }

    /** First page again (pull to refresh, retry). Drafts and downloads follow their own sources. */
    fun refresh() {
        if (category == LibraryCategory.DAILIES) return loadDailies()
        if (!isRemote) return
        pageJob?.cancel()
        _uiState.update { it.copy(isLoading = it.posts.isEmpty(), isRefreshing = it.posts.isNotEmpty(), isLoadingMore = false, error = null) }
        pageJob = viewModelScope.launch {
            val result = loadPage(offset = 0)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data!!
                        it.copy(isLoading = false, isRefreshing = false, posts = page.puzzles.map { p -> p.toPostItem() }, canLoadMore = page.hasMore)
                    }
                    is Resource.Error -> it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        posts = if (result.error.code == ErrorCode.UNAUTHORIZED) emptyList() else it.posts,
                        error = if (it.posts.isEmpty() || result.error.code == ErrorCode.UNAUTHORIZED) result.error.code else null,
                        canLoadMore = false,
                    )
                    is Resource.Loading -> it
                }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore || state.isLoading || state.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        pageJob = viewModelScope.launch {
            val result = loadPage(offset = state.posts.size)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data!!
                        val known = it.posts.map { p -> p.id }.toSet()
                        val more = page.puzzles.map { p -> p.toPostItem() }.filterNot { p -> p.id in known }
                        it.copy(isLoadingMore = false, posts = it.posts + more, canLoadMore = page.hasMore)
                    }
                    is Resource.Error -> it.copy(isLoadingMore = false, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
        }
    }

    private suspend fun loadPage(offset: Int): Resource<LibraryPage> {
        if (category == LibraryCategory.PLAYLIST) {
            return when (val result = getPlaylistPuzzles(categoryId, offset)) {
                is Resource.Success -> {
                    val page = result.data.orEmpty()
                    Resource.Success(LibraryPage(page, hasMore = page.size >= GetPlaylistPuzzles.PAGE_SIZE))
                }
                is Resource.Error -> Resource.Error(result.error)
                is Resource.Loading -> Resource.Loading()
            }
        }
        val list = serverList ?: return Resource.Success(LibraryPage(emptyList(), hasMore = false))
        val me = sessionManager.userProfile.value?.id ?: return Resource.Error(ErrorCode.UNAUTHORIZED)
        return getLibraryPage(list, me, offset)
    }

    // region Drafts: this device's crafting drafts, newest first.

    private fun observeDownloaded() {
        viewModelScope.launch {
            combine(observeDownloads(), observeDownloads.pendingResults) { list, pending -> list to pending.size }.collect { (list, pending) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        posts = list.map { d -> d.puzzle.toPostItem() },
                        manualDownloads = list.count { d -> !d.isAuto },
                        autoDownloads = list.count { d -> d.isAuto },
                        downloadLimit = offlineAllowance.manualLimit,
                        pendingResults = pending,
                    )
                }
            }
        }
    }

    private fun observeDrafts() {
        viewModelScope.launch {
            craftDraftRepository.drafts.collect { drafts ->
                val author = sessionManager.userProfile.value?.username
                _uiState.update { it.copy(isLoading = false, posts = drafts.map { d -> d.toPostItem(author) }) }
            }
        }
    }

    private fun CraftDraft.toPostItem(author: String?) = PostItem(
        id = id,
        title = title,
        author = author,
        createdAtEpochMillis = updatedAt,
        likes = 0,
        comments = 0,
        isLiked = false,
        isDraft = true,
        difficulty = null,
        size = size,
        // Mono drafts draw in black on the paper editor, which would vanish on the dark card; colour
        // drafts show their first ink colour (palette[0] is the background).
        accentColor = if (isColored) palette.getOrNull(1)?.hexToArgb() ?: DRAFT_ACCENT else DRAFT_ACCENT,
        pattern = cells,
        palette = if (isColored) palette.drop(1).map { it.hexToArgb() ?: DRAFT_ACCENT } else emptyList(),
    )

    // endregion

    // region Playlist: categoryId is the playlist id.

    private fun startPlaylist() {
        val playlistId = categoryId
        viewModelScope.launch {
            // Name from the shared cache (rename here or elsewhere); gone from a loaded cache = deleted.
            playlistRepository.playlists.collect { list ->
                val playlist = list?.firstOrNull { it.id == playlistId }
                when {
                    playlist != null -> _uiState.update { it.copy(playlistName = playlist.name) }
                    list != null && _uiState.value.playlistName != null -> _uiState.update { it.copy(isPlaylistGone = true) }
                }
            }
        }
        viewModelScope.launch {
            // Added or removed from a picker on this or another screen.
            playlistRepository.contentChanges.collect { id -> if (id == playlistId) refresh() }
        }
        viewModelScope.launch {
            val result = getPlaylist(playlistId)
            if (result is Resource.Error && result.error.code == ErrorCode.NOT_FOUND) {
                _uiState.update { it.copy(isPlaylistGone = true) }
            } else if (result is Resource.Success) {
                _uiState.update { it.copy(playlistName = result.data!!.name) }
            }
        }
        refresh()
    }

    fun renamePlaylist(name: String) {
        viewModelScope.launch {
            when (val result = renamePlaylistUseCase(categoryId, name)) {
                is Resource.Success -> _uiState.update { it.copy(playlistName = result.data!!.name) }
                else -> _uiState.update { it.copy(playlistActionFailed = true) }
            }
        }
    }

    fun deletePlaylist() {
        viewModelScope.launch {
            if (deletePlaylistUseCase(categoryId) is Resource.Success) _uiState.update { it.copy(isPlaylistGone = true) }
            else _uiState.update { it.copy(playlistActionFailed = true) }
        }
    }

    /** Takes the post whose menu is open out of this playlist; it leaves the list at once. */
    fun removeFromPlaylist(postId: String) {
        _uiState.update { it.copy(activeMenuPostId = null) }
        val state = _uiState.value
        val index = state.posts.indexOfFirst { it.id == postId }
        if (!state.isPlaylist || index < 0) return
        val removed = state.posts[index]
        _uiState.update { it.copy(posts = it.posts.filterNot { p -> p.id == postId }) }
        viewModelScope.launch {
            if (setPuzzleInPlaylist(categoryId, postId, inPlaylist = false) !is Resource.Success) {
                _uiState.update {
                    val posts = it.posts.toMutableList().apply { add(index.coerceAtMost(size), removed) }
                    it.copy(posts = posts, playlistActionFailed = true)
                }
            }
        }
    }

    fun dismissPlaylistActionFailed() {
        _uiState.update { it.copy(playlistActionFailed = false) }
    }

    // endregion

    /**
     * Daily Adventure: the last 30 dailies, newest first (D§7). The board shows empty (no spoiler);
     * a past day starts only for Pro, the game screen offers the paywall otherwise.
     */
    private fun loadDailies() {
        viewModelScope.launch {
            val days = getDailyDays(DAILY_ADVENTURE_DAYS).data.orEmpty()
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    posts = days.map { day ->
                        PostItem(
                            id = day.puzzleId,
                            title = day.title,
                            author = DAILY_AUTHOR,
                            createdAtEpochMillis = null,
                            likes = 0,
                            comments = 0,
                            isLiked = false,
                            isSolved = day.isCompleted,
                            difficulty = Difficulty.fromApi(day.difficulty),
                            size = day.size,
                            accentColor = if (day.isCompleted) SOLVED_ACCENT else OPEN_ACCENT,
                            pattern = day.grid ?: List(day.size) { List(day.size) { 0 } },
                            palette = day.paletteHex.mapNotNull { it.hexToArgb() },
                            isOfficial = true,
                            dailyDate = day.date,
                        )
                    },
                )
            }
        }
    }

    private companion object {
        const val DAILY_ADVENTURE_DAYS = 30
        const val DAILY_AUTHOR = "nonocraft"
        const val SOLVED_ACCENT = 0xFF22D3EE
        const val OPEN_ACCENT = 0xFF8B5CF6
        const val DRAFT_ACCENT = 0xFF4CAF50
    }

    fun handlePostAction(action: PostAction) {
        // A local draft has no likes, comments or post menu yet; it only opens in the editor.
        if (category == LibraryCategory.DRAFTS) return
        when (action) {
            is PostAction.LikeClick -> toggleLike(action.postId)
            is PostAction.CommentClick -> openComments(action.postId)
            is PostAction.MoreClick -> openMenu(action.postId)
            else -> {}
        }
    }

    /** Likes or unlikes at once; the server's answer wins, a failure puts it back. Drafts and dailies can't be liked. */
    private fun toggleLike(postId: String) {
        if (category == LibraryCategory.DRAFTS || category == LibraryCategory.DAILIES) return
        val post = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
        if (sessionManager.userProfile.value?.registeredId() == null || postId in pendingLikes) return
        pendingLikes += postId
        val liked = !post.isLiked
        updatePost(postId) { it.copy(isLiked = liked, likes = (it.likes + if (liked) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            val result = toggleLikeUseCase(postId)
            pendingLikes -= postId
            when (result) {
                is Resource.Success -> result.data?.let { r -> updatePost(postId) { it.copy(isLiked = r.isLiked, likes = r.likeCount) } }
                is Resource.Error -> updatePost(postId) { it.copy(isLiked = post.isLiked, likes = post.likes) }
                is Resource.Loading -> {}
            }
        }
    }

    private fun updatePost(postId: String, change: (PostItem) -> PostItem) {
        _uiState.update { state -> state.copy(posts = state.posts.map { if (it.id == postId) change(it) else it }) }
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

    fun openPlaylistDialog() {
        val currentPostId = _uiState.value.activeMenuPostId
        if (currentPostId != null) {
            _uiState.update { it.copy(activeMenuPostId = null, activePlaylistPostId = currentPostId) }
        }
    }

    fun closePlaylistDialog() {
        _uiState.update { it.copy(activePlaylistPostId = null) }
    }

    /** Downloaded list: removes the download. Elsewhere: keeps the puzzle for offline play (D§6). */
    fun downloadPuzzle(postId: String) {
        closeMenu()
        if (category == LibraryCategory.DOWNLOADED) {
            removeDownload(postId)
            return
        }
        viewModelScope.launch {
            val result = downloadPuzzleUseCase(postId)
            _uiState.update { it.copy(notice = result.toDownloadNotice()) }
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

    /** Reports the puzzle whose menu is open. */
    fun reportPost(postId: String, reason: ReportReason) {
        closeMenu()
        viewModelScope.launch {
            val result = reportContent(ReportTarget.PUZZLE, postId, reason)
            _uiState.update { it.copy(notice = if (result is Resource.Success) FeedNotice.REPORTED else FeedNotice.FAILED) }
        }
    }

    fun dismissNotice() = _uiState.update { it.copy(notice = null) }
}
