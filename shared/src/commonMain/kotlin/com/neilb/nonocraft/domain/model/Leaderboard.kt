package com.neilb.nonocraft.domain.model

/** Leaderboard tabs (D§9). Weekly resets Monday 00:00 UTC; Following ranks you among the people you follow this week. */
enum class LeaderboardTab(val period: String, val scope: String) {
    WEEKLY("week", "global"),
    MONTHLY("month", "global"),
    ALL_TIME("all", "global"),
    FOLLOWING("week", "following"),
}

data class LeaderboardEntry(
    val id: String,
    val username: String,
    val avatarPuzzleId: String?,
    val isPremium: Boolean,
    val stars: Int,
    /** Null while the player has no stars in the period. */
    val rank: Int?,
    /** 1–3: place in last week's top 3; shown as a badge this week. */
    val weeklyBadge: Int?,
    val isSelf: Boolean,
)

data class LeaderboardPage(
    val entries: List<LeaderboardEntry>,
    /** The caller's own row, pinned at the bottom; null signed out. */
    val me: LeaderboardEntry?,
    /** Epoch ms of the next reset; null for all-time. */
    val resetsAtMs: Long?,
    val hasMore: Boolean,
)
