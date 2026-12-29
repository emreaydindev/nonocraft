@file:OptIn(ExperimentalSerializationApi::class)

package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class PuzzleDto(
    val id: String,
    val title: String,
    val titleTr: String? = null,
    val description: String? = null,
    @SerialName("creatorId") val userId: String = "",
    @SerialName("creatorUsername") val username: String? = null,
    val size: Int,
    @Serializable(with = PaletteHexSerializer::class) val paletteHex: List<String> = emptyList(),
    @Serializable(with = GridSerializer::class) val grid: List<List<Int>> = emptyList(),
    val type: String? = null,
    val difficulty: String? = null,
    val isPublic: Boolean? = null,
    val isSolvable: Boolean? = null,
    @SerialName("likesCount") val likeCount: Int? = null,
    @SerialName("commentsCount") val commentCount: Int? = null,
    @SerialName("playsCount") val playCount: Int? = null,
    val isLiked: Boolean? = null,
    /** The caller follows the creator (feed items). */
    val isFollowing: Boolean? = null,
    /** `isSolved` on feed items. */
    @JsonNames("isSolved") val isCompleted: Boolean? = null,
    val createdAt: String? = null,
    @JsonNames("daily_date") val dailyDate: String? = null,
    val timeLimitSeconds: Long? = null,
    val maxLives: Int? = null,
    val creatorAvatarPuzzleId: String? = null,
    val isPinned: Boolean? = null,
    val bestRating: Int? = null,
    /** `hand`, `photo` or `ai`; null when unknown. */
    val origin: String? = null,
    val aiColored: Boolean? = null,
)

@Serializable
/** `POST /puzzles` for a player: a published community puzzle or a private server draft. */
data class CreatePuzzleRequest(
    val title: String,
    val description: String? = null,
    val size: Int,
    /** `community` (published) or `draft` (private to the owner). */
    val type: String,
    val grid: CreatePuzzleGrid,
    val difficulty: String? = null,
    /** `hand`, `photo` or `ai` ([com.neilb.nonocraft.domain.model.PuzzleOrigin]). */
    val origin: String? = null,
    /** AI chose the colours. */
    val aiColored: Boolean = false,
)

@Serializable
data class CreatePuzzleGrid(
    /** `#RRGGBB`; index 0 is the background. */
    val palette: List<String>,
    /** `cells[r][c]`: 0 empty, else an index into [palette]. */
    val cells: List<List<Int>>,
)

/** `PUT /users/me/avatar` with a picture of its own instead of a puzzle id. */
@Serializable
data class AvatarDrawingRequest(val drawing: AvatarDrawing)

@Serializable
data class AvatarDrawing(val size: Int, val grid: CreatePuzzleGrid)

@Serializable
data class AvatarResponse(val avatarPuzzleId: String? = null)

@Serializable
data class CreatePuzzleResponse(
    val id: String,
    val solvable: Boolean = false,
    val unique: Boolean = false,
)

@Serializable
data class PuzzleListResponse(
    val puzzles: List<PuzzleDto>
)

@Serializable
data class LikeResponse(
    val liked: Boolean? = null,
    @SerialName("likesCount") val likeCount: Int? = null
)

@Serializable
data class CompleteResponse(
    val starsAwarded: Int = 0,
    val totalStars: Int = 0,
    val crystalsEarned: Int = 0
)
