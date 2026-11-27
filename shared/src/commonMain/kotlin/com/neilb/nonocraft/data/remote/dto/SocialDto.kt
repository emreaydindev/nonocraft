package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One item of `GET /puzzles/:id/comments`. */
@Serializable
data class CommentDto(
    val id: String,
    val puzzleId: String,
    val userId: String,
    val username: String? = null,
    val avatarPuzzleId: String? = null,
    val isPremium: Boolean? = null,
    @SerialName("content") val text: String,
    @SerialName("likesCount") val likeCount: Int? = null,
    val isLiked: Boolean? = null,
    val isOwn: Boolean? = null,
    val createdAt: String? = null
)

@Serializable
data class CreateCommentRequest(
    @SerialName("content") val text: String
)

/** `POST /puzzles/:id/comments` answers only the new id. */
@Serializable
data class CreatedIdDto(val id: String)

/** `POST /comments/:id/like` toggles. */
@Serializable
data class CommentLikeDto(
    val liked: Boolean,
    val likesCount: Int
)

/** Body of `POST /{puzzles|comments|users}/:id/report`; the server stores [reason] as is. */
@Serializable
data class ReportRequest(
    val reason: String
)

/** One item of `GET /users/me/blocks`. */
@Serializable
data class BlockedUserDto(
    val id: String,
    val username: String? = null,
    val avatarPuzzleId: String? = null,
    val blockedAt: String? = null
)
