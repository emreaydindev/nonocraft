package com.neilb.nonocraft.domain.model

/** A run of [count] consecutive cells of palette colour [colorIndex] (1-based; 0 = empty). */
data class Clue(
    val count: Int,
    val colorIndex: Int
)

data class Puzzle(
    val id: String,
    val title: String,
    val description: String?,
    val userId: String,
    val username: String?,
    val size: Int,
    /** Ink colours only: colour index i (1-based, as in [grid] and [Clue]) is `paletteHex[i - 1]`; no background. */
    val paletteHex: List<String>,
    val grid: List<List<Int>>,
    val type: String?,
    val difficulty: String?,
    val isPublic: Boolean,
    val likeCount: Int,
    val commentCount: Int,
    val playCount: Int,
    val isLiked: Boolean,
    val isCompleted: Boolean,
    /** The caller follows the creator; only feed items carry it. */
    val isFollowing: Boolean = false,
    val createdAt: String?,
    val dailyDate: String?,
    val timeLimitSeconds: Long? = null,
    val maxLives: Int = 3,
    val creatorAvatarPuzzleId: String? = null,
    /** An admin's pick, first in Featured (D§10). */
    val isPinned: Boolean = false,
    /** The caller's best result, 1–3 stars; only Library › Solved carries it. */
    val bestRating: Int? = null,
    /** How it was drawn; null when unknown. */
    val origin: PuzzleOrigin? = null,
    /** AI chose the colours of a drawing it didn't make. */
    val isAiColored: Boolean = false,
    /** The Turkish name of an official picture; [title] is English then. */
    val titleTr: String? = null,
    /** The colour behind the finished picture (`#RRGGBB`); null for a plain board. Not shown while playing. */
    val backgroundHex: String? = null,
)

data class CompletionResult(
    val starsAwarded: Int,
    val totalStars: Int
)

data class LikeResult(
    val isLiked: Boolean,
    val likeCount: Int
)
