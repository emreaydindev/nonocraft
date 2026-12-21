package com.neilb.nonocraft.domain.model

/** A comment on a puzzle (DECISIONS.md §12). */
data class Comment(
    val id: String,
    val puzzleId: String,
    val userId: String,
    /** Null when the server has no name for the author. */
    val username: String?,
    val text: String,
    val likeCount: Int,
    val isLiked: Boolean,
    /** Written by the signed-in player: they may delete it, not report it. */
    val isOwn: Boolean,
    val authorIsPro: Boolean,
    val createdAtEpochMillis: Long?,
    val avatarPuzzleId: String? = null,
)

/** The player posted ([delta] 1) or deleted (-1) a comment on [puzzleId]. */
data class CommentCountChange(val puzzleId: String, val delta: Int)

data class CommentLikeResult(val isLiked: Boolean, val likeCount: Int)

/** What a report is about; each maps to its own endpoint. */
enum class ReportTarget(internal val path: String) {
    PUZZLE("puzzles"),
    COMMENT("comments"),
    USER("users"),
}

/** Why: sent to the server as [apiName] and shown in the admin queue. */
enum class ReportReason(val apiName: String) {
    SPAM("spam"),
    OFFENSIVE("offensive"),
    INAPPROPRIATE("inappropriate"),
    COPYRIGHT("copyright"),
    OTHER("other"),
}

data class BlockedUser(val id: String, val username: String?, val avatarPuzzleId: String? = null)
