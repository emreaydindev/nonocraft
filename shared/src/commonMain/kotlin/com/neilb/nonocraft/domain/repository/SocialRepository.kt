package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.BlockedUser
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.CommentCountChange
import com.neilb.nonocraft.domain.model.CommentLikeResult
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Comments, reports and blocks (DECISIONS.md §12). */
interface SocialRepository {
    /**
     * Users the player blocked on this device since launch. Screens drop their posts and comments
     * at once; the server already hides them on the next load.
     */
    val blockedUserIds: StateFlow<Set<String>>

    /** Post cards add these to the comment count they show. */
    val commentCountChanges: SharedFlow<CommentCountChange>

    suspend fun getComments(puzzleId: String, limit: Int, offset: Int): Resource<List<Comment>>
    /** Returns the new comment's id. */
    suspend fun createComment(puzzleId: String, text: String): Resource<String>
    suspend fun deleteComment(commentId: String, puzzleId: String): Resource<Unit>
    suspend fun toggleCommentLike(commentId: String): Resource<CommentLikeResult>
    suspend fun report(target: ReportTarget, targetId: String, reason: ReportReason): Resource<Unit>
    suspend fun setBlocked(userId: String, blocked: Boolean): Resource<Unit>
    suspend fun getBlockedUsers(limit: Int, offset: Int): Resource<List<BlockedUser>>
}
