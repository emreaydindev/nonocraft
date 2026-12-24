package com.neilb.nonocraft.presentation.screens.comments

import com.neilb.nonocraft.domain.use_case.config.ObserveRemoteConfig
import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.domain.model.registeredId
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.repository.SocialRepository
import com.neilb.nonocraft.domain.use_case.social.DeleteComment
import com.neilb.nonocraft.domain.use_case.social.GetComments
import com.neilb.nonocraft.domain.use_case.social.PostComment
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.domain.use_case.social.ToggleCommentLike
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One-off message after an action; the UI shows it once and calls [CommentsViewModel.dismissNotice]. */
enum class CommentsNotice { REPORTED, BLOCKED, DELETED, FAILED }

data class CommentsUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    /** The first page failed. */
    val error: ErrorCode? = null,
    val comments: List<Comment> = emptyList(),
    val isPosting: Boolean = false,
    /** Why the last post failed (validation, blocked, network…); cleared on the next try. */
    val postError: ErrorCode? = null,
    /** Bumped after each successful post so the UI can clear its text field. */
    val postedCount: Int = 0,
    val isSignedIn: Boolean = false,
    /** A guest tried to post, like, report or block. */
    val showSignInPrompt: Boolean = false,
    /** The server answered `EMAIL_NOT_VERIFIED` (D§12): show the code sheet, then post again. */
    val needsEmailVerification: Boolean = false,
    val notice: CommentsNotice? = null,
) {
    val isEmpty: Boolean get() = !isLoading && error == null && comments.isEmpty()
}

/**
 * The comments sheet of one puzzle (DECISIONS.md §12): list with paging, post, delete your own, like,
 * report and block the author. Reads `puzzleId` from the [SavedStateHandle].
 */
class CommentsViewModel(
    savedStateHandle: SavedStateHandle,
    private val getComments: GetComments,
    private val postComment: PostComment,
    private val deleteComment: DeleteComment,
    private val toggleCommentLike: ToggleCommentLike,
    private val reportContent: ReportContent,
    private val setBlocked: SetBlocked,
    socialRepository: SocialRepository,
    private val sessionManager: SessionManager,
    reload: ReloadSignal = ReloadSignal(),
    private val observeRemoteConfig: ObserveRemoteConfig? = null,
) : ViewModel() {

    private val puzzleId: String = savedStateHandle[PUZZLE_ID_KEY] ?: ""

    private val _uiState = MutableStateFlow(CommentsUiState(isSignedIn = sessionManager.userProfile.value?.registeredId() != null))
    val uiState: StateFlow<CommentsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val pendingLikes = mutableSetOf<String>()

    init {
        viewModelScope.launch { reload.events.collect { if (_uiState.value.error != null) refresh() } }
        refresh()
        viewModelScope.launch {
            sessionManager.userProfile.collect { user -> _uiState.update { it.copy(isSignedIn = user?.registeredId() != null) } }
        }
        viewModelScope.launch {
            // A block from here or another screen drops that user's comments at once.
            socialRepository.blockedUserIds.collect { blocked ->
                if (blocked.isNotEmpty()) _uiState.update { s -> s.copy(comments = s.comments.filterNot { it.userId in blocked }) }
            }
        }
    }

    /** First page again (sheet opened, retry, after posting). */
    fun refresh() {
        loadJob?.cancel()
        if (observeRemoteConfig?.invoke()?.value?.socialEnabled == false) {
            _uiState.update { it.copy(isLoading = false, comments = emptyList(), canLoadMore = false, error = ErrorCode.SOCIAL_OFF) }
            return
        }
        _uiState.update { it.copy(isLoading = it.comments.isEmpty(), isLoadingMore = false, error = null) }
        loadJob = viewModelScope.launch {
            val result = getComments(puzzleId, offset = 0)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty()
                        it.copy(isLoading = false, comments = page, canLoadMore = page.size >= GetComments.PAGE_SIZE)
                    }
                    is Resource.Error -> it.copy(
                        isLoading = false,
                        error = if (it.comments.isEmpty()) result.error.code else null,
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
        loadJob = viewModelScope.launch {
            val result = getComments(puzzleId, offset = state.comments.size)
            ensureActive()
            _uiState.update {
                when (result) {
                    is Resource.Success -> {
                        val page = result.data.orEmpty()
                        it.copy(
                            isLoadingMore = false,
                            comments = (it.comments + page).distinctBy { c -> c.id },
                            canLoadMore = page.size >= GetComments.PAGE_SIZE,
                        )
                    }
                    is Resource.Error -> it.copy(isLoadingMore = false, canLoadMore = false)
                    is Resource.Loading -> it
                }
            }
        }
    }

    /** The comment waiting for the code sheet; posted again once the e-mail is verified. */
    private var pendingComment: String? = null

    fun post(text: String) {
        if (!signedIn() || _uiState.value.isPosting || text.isBlank()) return
        _uiState.update { it.copy(isPosting = true, postError = null) }
        viewModelScope.launch {
            when (val result = postComment(puzzleId, text)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isPosting = false, postedCount = it.postedCount + 1) }
                    refresh()
                }
                is Resource.Error -> {
                    val unverified = result.error.code == ErrorCode.EMAIL_NOT_VERIFIED
                    if (unverified) pendingComment = text
                    _uiState.update {
                        it.copy(
                            isPosting = false,
                            postError = if (unverified) null else result.error.code,
                            showSignInPrompt = it.showSignInPrompt || result.error.code == ErrorCode.UNAUTHORIZED,
                            needsEmailVerification = unverified,
                        )
                    }
                }
                is Resource.Loading -> {}
            }
        }
    }

    /** Own comments only; it leaves the list at once and comes back if the server refuses. */
    fun delete(commentId: String) {
        val state = _uiState.value
        val index = state.comments.indexOfFirst { it.id == commentId }
        if (index < 0 || !state.comments[index].isOwn) return
        val comment = state.comments[index]
        _uiState.update { it.copy(comments = it.comments.filterNot { c -> c.id == commentId }) }
        viewModelScope.launch {
            when (deleteComment(commentId, puzzleId)) {
                is Resource.Success -> _uiState.update { it.copy(notice = CommentsNotice.DELETED) }
                is Resource.Error -> _uiState.update {
                    val restored = it.comments.toMutableList().apply { add(index.coerceAtMost(size), comment) }
                    it.copy(comments = restored, notice = CommentsNotice.FAILED)
                }
                is Resource.Loading -> {}
            }
        }
    }

    /** Flips at once; the server's state and count win, a failure puts it back. */
    fun toggleLike(commentId: String) {
        val comment = _uiState.value.comments.firstOrNull { it.id == commentId } ?: return
        if (!signedIn() || commentId in pendingLikes) return
        pendingLikes += commentId
        val liked = !comment.isLiked
        update(commentId) { it.copy(isLiked = liked, likeCount = (it.likeCount + if (liked) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            val result = toggleCommentLike(commentId)
            pendingLikes -= commentId
            when (result) {
                is Resource.Success -> result.data?.let { r -> update(commentId) { it.copy(isLiked = r.isLiked, likeCount = r.likeCount) } }
                is Resource.Error -> update(commentId) { it.copy(isLiked = comment.isLiked, likeCount = comment.likeCount) }
                is Resource.Loading -> {}
            }
        }
    }

    fun report(commentId: String, reason: ReportReason) {
        if (!signedIn()) return
        viewModelScope.launch {
            val result = reportContent(ReportTarget.COMMENT, commentId, reason)
            _uiState.update { it.copy(notice = if (result is Resource.Success) CommentsNotice.REPORTED else CommentsNotice.FAILED) }
        }
    }

    /** Blocks the comment's author; their comments leave the list through [SocialRepository.blockedUserIds]. */
    fun blockAuthor(commentId: String) {
        val comment = _uiState.value.comments.firstOrNull { it.id == commentId } ?: return
        if (comment.isOwn || !signedIn()) return
        viewModelScope.launch {
            val result = setBlocked(comment.userId, blocked = true)
            _uiState.update { it.copy(notice = if (result is Resource.Success) CommentsNotice.BLOCKED else CommentsNotice.FAILED) }
        }
    }

    fun dismissNotice() = _uiState.update { it.copy(notice = null) }

    fun dismissSignInPrompt() = _uiState.update { it.copy(showSignInPrompt = false) }

    /** The code sheet verified the e-mail: the waiting comment goes out. */
    fun onEmailVerified() {
        _uiState.update { it.copy(needsEmailVerification = false) }
        pendingComment?.let { pendingComment = null; post(it) }
    }

    /** Closed without verifying; the text stays in the field. */
    fun dismissEmailVerification() {
        pendingComment = null
        _uiState.update { it.copy(needsEmailVerification = false) }
    }

    private fun update(commentId: String, change: (Comment) -> Comment) {
        _uiState.update { s -> s.copy(comments = s.comments.map { if (it.id == commentId) change(it) else it }) }
    }

    private fun signedIn(): Boolean {
        if (_uiState.value.isSignedIn) return true
        _uiState.update { it.copy(showSignInPrompt = true) }
        return false
    }

    companion object {
        const val PUZZLE_ID_KEY = "puzzleId"
    }
}
