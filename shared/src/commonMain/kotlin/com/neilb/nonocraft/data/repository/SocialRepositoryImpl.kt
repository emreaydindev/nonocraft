package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toBlockedUser
import com.neilb.nonocraft.data.mapper.toComment
import com.neilb.nonocraft.data.remote.dto.CreateCommentRequest
import com.neilb.nonocraft.data.remote.dto.ReportRequest
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.SocialApiService
import com.neilb.nonocraft.domain.model.BlockedUser
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.CommentCountChange
import com.neilb.nonocraft.domain.model.CommentLikeResult
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.model.ReportTarget
import com.neilb.nonocraft.domain.repository.SocialRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SocialRepositoryImpl(
    private val api: SocialApiService
) : SocialRepository {

    private val blocked = MutableStateFlow<Set<String>>(emptySet())
    override val blockedUserIds: StateFlow<Set<String>> = blocked.asStateFlow()

    private val commentCounts = MutableSharedFlow<CommentCountChange>(extraBufferCapacity = 16)
    override val commentCountChanges: SharedFlow<CommentCountChange> = commentCounts.asSharedFlow()

    override suspend fun getComments(puzzleId: String, limit: Int, offset: Int): Resource<List<Comment>> =
        safeApiCall { api.getComments(puzzleId, limit, offset) }.mapNullable { list -> list.orEmpty().map { it.toComment() } }

    override suspend fun createComment(puzzleId: String, text: String): Resource<String> =
        safeApiCall { api.createComment(puzzleId, CreateCommentRequest(text)) }.mapNullable { it?.id.orEmpty() }
            .also { if (it is Resource.Success) commentCounts.tryEmit(CommentCountChange(puzzleId, 1)) }

    override suspend fun deleteComment(commentId: String, puzzleId: String): Resource<Unit> =
        safeApiCall { api.deleteComment(commentId) }
            .also { if (it is Resource.Success) commentCounts.tryEmit(CommentCountChange(puzzleId, -1)) }

    override suspend fun toggleCommentLike(commentId: String): Resource<CommentLikeResult> =
        safeApiCall { api.toggleCommentLike(commentId) }
            .mapNullable { CommentLikeResult(isLiked = it?.liked ?: false, likeCount = it?.likesCount ?: 0) }

    override suspend fun report(target: ReportTarget, targetId: String, reason: ReportReason): Resource<Unit> =
        safeApiCall { api.report(target.path, targetId, ReportRequest(reason.apiName)) }

    override suspend fun setBlocked(userId: String, blocked: Boolean): Resource<Unit> {
        val result = safeApiCall { if (blocked) api.blockUser(userId) else api.unblockUser(userId) }
        if (result is Resource.Success) this.blocked.update { if (blocked) it + userId else it - userId }
        return result
    }

    override suspend fun getBlockedUsers(limit: Int, offset: Int): Resource<List<BlockedUser>> =
        safeApiCall { api.getBlockedUsers(limit, offset) }.mapNullable { list -> list.orEmpty().map { it.toBlockedUser() } }
}

/** Like [com.neilb.nonocraft.common.mapData], for endpoints whose `data` may be absent. */
private inline fun <T, R> Resource<T>.mapNullable(transform: (T?) -> R): Resource<R> = when (this) {
    is Resource.Success -> Resource.Success(transform(data))
    is Resource.Error -> Resource.Error(error)
    is Resource.Loading -> Resource.Loading()
}
