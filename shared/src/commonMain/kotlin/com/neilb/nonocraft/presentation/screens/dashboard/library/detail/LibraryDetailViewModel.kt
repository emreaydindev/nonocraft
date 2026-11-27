package com.neilb.nonocraft.presentation.screens.dashboard.library.detail

import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.presentation.model.epochMillisAgo
import com.neilb.nonocraft.presentation.model.Difficulty
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import kotlinx.coroutines.launch
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import com.neilb.nonocraft.domain.use_case.playlist.DeletePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylistPuzzles
import com.neilb.nonocraft.domain.use_case.playlist.RenamePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.SetPuzzleInPlaylist
import com.neilb.nonocraft.presentation.mapper.toPostItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Which library list this is; the UI shows the localized title. */
enum class LibraryCategory { LIKED, DOWNLOADED, SHARED, DRAFTS, COMPLETED, DAILIES, PLAYLIST }

data class LibraryDetailUiState(
    val category: LibraryCategory = LibraryCategory.PLAYLIST,
    /** The user's own playlist name when [category] is [LibraryCategory.PLAYLIST] and it is known. */
    val playlistName: String? = null,
    val posts: List<PostItem> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    /** The first page failed. */
    val error: ErrorCode? = null,
    val activeCommentPostId: String? = null,
    val activeMenuPostId: String? = null,
    val activePlaylistPostId: String? = null,
    /** The playlist was deleted here or elsewhere: the screen closes. */
    val isPlaylistGone: Boolean = false,
    /** A rename, delete or remove failed. */
    val playlistActionFailed: Boolean = false,
) {
    /** One of the player's playlists: rename, delete and "Remove from playlist" apply. */
    val isPlaylist: Boolean get() = category == LibraryCategory.PLAYLIST
}

class LibraryDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val getDailyDays: GetDailyDays,
    private val getPlaylist: GetPlaylist,
    private val getPlaylistPuzzles: GetPlaylistPuzzles,
    private val renamePlaylistUseCase: RenamePlaylist,
    private val deletePlaylistUseCase: DeletePlaylist,
    private val setPuzzleInPlaylist: SetPuzzleInPlaylist,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    // Same key as the `categoryId` property of the navigation route.
    private val categoryId: String = savedStateHandle["categoryId"] ?: ""

    private val _uiState = MutableStateFlow(LibraryDetailUiState())
    val uiState: StateFlow<LibraryDetailUiState> = _uiState.asStateFlow()

    init {
        loadCategoryData()
    }

    private fun loadCategoryData() {
        val (category, mockPosts) = when (categoryId) {
            "liked" -> LibraryCategory.LIKED to getMockLikedPosts()
            "downloaded" -> LibraryCategory.DOWNLOADED to getMockDownloadedPosts()
            "shared" -> LibraryCategory.SHARED to getMockSharedPosts()
            "drafts" -> LibraryCategory.DRAFTS to getMockDraftPosts()
            "completed" -> LibraryCategory.COMPLETED to getMockCompletedPosts()
            "dailies" -> LibraryCategory.DAILIES to emptyList()
            else -> LibraryCategory.PLAYLIST to emptyList()
        }

        _uiState.update {
            it.copy(
                category = category,
                posts = mockPosts,
                isLoading = category == LibraryCategory.DAILIES || category == LibraryCategory.PLAYLIST
            )
        }
        when (category) {
            LibraryCategory.DAILIES -> loadDailies()
            LibraryCategory.PLAYLIST -> startPlaylist()
            else -> {}
        }
    }

    // region Playlist: categoryId is the playlist id.

    private var playlistJob: Job? = null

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
            playlistRepository.contentChanges.collect { id -> if (id == playlistId) refreshPlaylist() }
        }
        viewModelScope.launch {
            val result = getPlaylist(playlistId)
            if (result is Resource.Error && result.error.code == ErrorCode.NOT_FOUND) {
                _uiState.update { it.copy(isPlaylistGone = true) }
            } else if (result is Resource.Success) {
                _uiState.update { it.copy(playlistName = result.data!!.name) }
            }
        }
        refreshPlaylist()
    }

    /** First page of the playlist's puzzles again. */
    fun refreshPlaylist() {
        if (!_uiState.value.isPlaylist) return
        playlistJob?.cancel()
        _uiState.update { it.copy(isLoading = it.posts.isEmpty(), isLoadingMore = false, error = null) }
        playlistJob = viewModelScope.launch {
            val result = getPlaylistPuzzles(categoryId, offset = 0)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty()
                        it.copy(isLoading = false, posts = page.map { p -> p.toPostItem() }, canLoadMore = page.size >= GetPlaylistPuzzles.PAGE_SIZE)
                    }
                    is Resource.Error -> it.copy(isLoading = false, error = if (it.posts.isEmpty()) result.error.code else null, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.isPlaylist || !state.canLoadMore || state.isLoading || state.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        playlistJob = viewModelScope.launch {
            val result = getPlaylistPuzzles(categoryId, offset = state.posts.size)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty().map { p -> p.toPostItem() }
                        val known = it.posts.map { p -> p.id }.toSet()
                        it.copy(isLoadingMore = false, posts = it.posts + page.filterNot { p -> p.id in known }, canLoadMore = page.size >= GetPlaylistPuzzles.PAGE_SIZE)
                    }
                    is Resource.Error -> it.copy(isLoadingMore = false, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
        }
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
                            difficulty = Difficulty.fromApi(day.difficulty),
                            size = day.size,
                            accentColor = if (day.isCompleted) SOLVED_ACCENT else OPEN_ACCENT,
                            pattern = List(day.size) { List(day.size) { 0 } },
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

    private fun toggleFollow(postId: String) {
        _uiState.update { state ->
            val updatedPosts = state.posts.map { post ->
                if (post.id == postId) post.copy(isFollowed = !post.isFollowed) else post
            }
            state.copy(posts = updatedPosts)
        }
    }

    private fun toggleLike(postId: String) {
        _uiState.update { state ->
            val updatedPosts = state.posts.map { post ->
                if (post.id == postId) {
                    val newLikeStatus = !post.isLiked
                    val newLikeCount = if (newLikeStatus) post.likes + 1 else post.likes - 1
                    post.copy(isLiked = newLikeStatus, likes = newLikeCount)
                } else {
                    post
                }
            }
            state.copy(posts = updatedPosts)
        }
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

    fun downloadPuzzle(postId: String) {
        closeMenu()
    }

    private fun getMockLikedPosts(): List<PostItem> = listOf(
        PostItem(
            id = "liked_1", title = "Heart", author = "ali", createdAtEpochMillis = epochMillisAgo(5.hours), likes = 88, comments = 4,
            isLiked = true, difficulty = Difficulty.EASY, size = 5, accentColor = 0xFFFF4444,
            pattern = listOf(
                listOf(0, 1, 0, 1, 0), listOf(1, 1, 1, 1, 1), listOf(1, 1, 1, 1, 1),
                listOf(0, 1, 1, 1, 0), listOf(0, 0, 1, 0, 0)
            )
        ),
        PostItem(
            id = "liked_2", title = "Star", author = "zeynep", createdAtEpochMillis = epochMillisAgo(1.days), likes = 150, comments = 22,
            isLiked = true, difficulty = Difficulty.MEDIUM, size = 5, accentColor = 0xFFFFD700,
            pattern = listOf(
                listOf(0, 0, 1, 0, 0), listOf(0, 1, 1, 1, 0), listOf(1, 1, 1, 1, 1),
                listOf(0, 1, 1, 1, 0), listOf(0, 0, 1, 0, 0)
            )
        )
    )

    private fun getMockDownloadedPosts(): List<PostItem> = listOf(
        PostItem(
            id = "dl_1", title = "Night Skyline", author = "neilb", createdAtEpochMillis = epochMillisAgo(3.days), likes = 45, comments = 7,
            isLiked = false, difficulty = Difficulty.HARD, size = 8, accentColor = 0xFF00FFCC,
            pattern = listOf(
                listOf(1, 1, 1, 1, 1, 1, 1, 1), listOf(1, 0, 0, 0, 0, 0, 0, 1),
                listOf(1, 0, 1, 1, 1, 1, 0, 1), listOf(1, 0, 1, 0, 0, 1, 0, 1),
                listOf(1, 0, 1, 0, 0, 1, 0, 1), listOf(1, 0, 1, 1, 1, 1, 0, 1),
                listOf(1, 0, 0, 0, 0, 0, 0, 1), listOf(1, 1, 1, 1, 1, 1, 1, 1)
            )
        )
    )

    private fun getMockSharedPosts(): List<PostItem> = listOf(
        PostItem(
            id = "shared_1", title = "Sword", author = "your_username", createdAtEpochMillis = epochMillisAgo(7.days), likes = 12, comments = 1,
            isLiked = false, difficulty = Difficulty.EASY, size = 5, accentColor = 0xFFAAAAAA,
            pattern = listOf(
                listOf(0, 0, 0, 0, 1), listOf(0, 0, 0, 1, 0), listOf(0, 0, 1, 0, 0),
                listOf(0, 1, 0, 0, 0), listOf(1, 0, 0, 0, 0)
            )
        )
    )

    private fun getMockDraftPosts(): List<PostItem> = listOf(
        PostItem(
            id = "draft_1", title = "Mushroom (draft)", author = "your_username", createdAtEpochMillis = epochMillisAgo(Duration.ZERO), likes = 0, comments = 0,
            isLiked = false, difficulty = null, size = 6, accentColor = 0xFF4CAF50,
            pattern = listOf(
                listOf(0, 1, 1, 1, 1, 0), listOf(1, 1, 1, 1, 1, 1), listOf(1, 0, 1, 1, 0, 1),
                listOf(1, 1, 1, 1, 1, 1), listOf(0, 0, 1, 1, 0, 0), listOf(0, 0, 1, 1, 0, 0)
            )
        )
    )

    private fun getMockCompletedPosts(): List<PostItem> = listOf(
        PostItem(
            id = "comp_1", title = "Cat", author = "system", createdAtEpochMillis = epochMillisAgo(30.days), likes = 890, comments = 120,
            isLiked = true, difficulty = Difficulty.MEDIUM, size = 5, accentColor = 0xFFFF9800,
            pattern = listOf(
                listOf(1, 0, 0, 0, 1), listOf(1, 1, 0, 1, 1), listOf(1, 1, 1, 1, 1),
                listOf(0, 1, 1, 1, 0), listOf(0, 1, 0, 1, 0)
            )
        )
    )
}