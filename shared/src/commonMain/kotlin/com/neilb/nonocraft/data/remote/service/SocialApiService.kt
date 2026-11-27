package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.*
import com.neilb.nonocraft.data.remote.unitBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/** Comments, reports and blocks (DECISIONS.md §12). */
class SocialApiService(private val client: HttpClient) {

    suspend fun getComments(puzzleId: String, limit: Int, offset: Int): ApiResponse<List<CommentDto>> =
        client.get("puzzles/$puzzleId/comments") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()

    suspend fun createComment(puzzleId: String, request: CreateCommentRequest): ApiResponse<CreatedIdDto> =
        client.post("puzzles/$puzzleId/comments") { setBody(request) }.body()

    suspend fun deleteComment(commentId: String): ApiResponse<Unit> =
        client.delete("comments/$commentId").unitBody()

    suspend fun toggleCommentLike(commentId: String): ApiResponse<CommentLikeDto> =
        client.post("comments/$commentId/like").body()

    /** [targetPath] is `puzzles`, `comments` or `users`. */
    suspend fun report(targetPath: String, targetId: String, request: ReportRequest): ApiResponse<Unit> =
        client.post("$targetPath/$targetId/report") { setBody(request) }.unitBody()

    suspend fun blockUser(userId: String): ApiResponse<Unit> =
        client.post("users/$userId/block").unitBody()

    suspend fun unblockUser(userId: String): ApiResponse<Unit> =
        client.delete("users/$userId/block").unitBody()

    suspend fun getBlockedUsers(limit: Int, offset: Int): ApiResponse<List<BlockedUserDto>> =
        client.get("users/me/blocks") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()
}
