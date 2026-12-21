package com.neilb.nonocraft.presentation.social

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.BlockedUser
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.CommentCountChange
import com.neilb.nonocraft.domain.model.CommentLikeResult
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.repository.SocialRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** In-memory comments, reports and blocks; [requests] records each call as "METHOD path". */
class FakeSocialRepository : SocialRepository {
    val requests = mutableListOf<String>()
    val comments = mutableListOf<Comment>()
    var failNext: ErrorCode? = null
    private val blocked = MutableStateFlow<Set<String>>(emptySet())
    override val blockedUserIds: StateFlow<Set<String>> = blocked

    private val counts = MutableSharedFlow<CommentCountChange>(extraBufferCapacity = 16)
    override val commentCountChanges = counts

    private fun <T> answer(ok: () -> T): Resource<T> {
        val fail = failNext ?: return Resource.Success(ok())
        failNext = null
        return Resource.Error(AppError(fail))
    }

    override suspend fun getComments(puzzleId: String, limit: Int, offset: Int): Resource<List<Comment>> {
        requests += "GET puzzles/$puzzleId/comments?offset=$offset"
        return answer { comments.filter { it.puzzleId == puzzleId && it.userId !in blocked.value }.drop(offset).take(limit) }
    }

    override suspend fun createComment(puzzleId: String, text: String): Resource<String> {
        requests += "POST puzzles/$puzzleId/comments $text"
        return answer {
            val id = "c${comments.size + 1}"
            comments.add(0, comment(id, "me", text, puzzleId = puzzleId, own = true))
            counts.tryEmit(CommentCountChange(puzzleId, 1))
            id
        }
    }

    override suspend fun deleteComment(commentId: String, puzzleId: String): Resource<Unit> {
        requests += "DELETE comments/$commentId"
        return answer { comments.removeAll { it.id == commentId }; counts.tryEmit(CommentCountChange(puzzleId, -1)); Unit }
    }

    override suspend fun toggleCommentLike(commentId: String): Resource<CommentLikeResult> {
        requests += "POST comments/$commentId/like"
        return answer { CommentLikeResult(isLiked = true, likeCount = 9) }
    }

    override suspend fun report(target: ReportTarget, targetId: String, reason: ReportReason): Resource<Unit> {
        requests += "POST ${target.name.lowercase()}/$targetId/report ${reason.apiName}"
        return answer { }
    }

    override suspend fun setBlocked(userId: String, blocked: Boolean): Resource<Unit> {
        requests += "${if (blocked) "POST" else "DELETE"} users/$userId/block"
        return answer { this.blocked.update { if (blocked) it + userId else it - userId } }
    }

    override suspend fun getBlockedUsers(limit: Int, offset: Int): Resource<List<BlockedUser>> =
        Resource.Success(blocked.value.map { BlockedUser(it, null) })
}

fun comment(id: String, author: String, text: String = id, puzzleId: String = "p1", own: Boolean = false, likes: Int = 0) = Comment(
    id = id, puzzleId = puzzleId, userId = author, username = "name_$author", text = text, likeCount = likes,
    isLiked = false, isOwn = own, authorIsPro = false, createdAtEpochMillis = 0L,
)
