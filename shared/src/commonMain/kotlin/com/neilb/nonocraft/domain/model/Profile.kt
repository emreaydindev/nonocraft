package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/** Another player's (or your own) public profile, `GET /users/:id`. */
data class PublicProfile(
    val id: String,
    val username: String,
    val bio: String?,
    /** The puzzle drawn as the avatar; null shows the initial. */
    val avatarPuzzleId: String?,
    val isPremium: Boolean,
    val stars: Int,
    val streakCount: Int,
    val solvedPuzzles: Int,
    val solvedDailies: Int,
    val followersCount: Int,
    val followingCount: Int,
    /** Published community puzzles. */
    val postsCount: Int,
    /** Likes received on those puzzles. */
    val likesCount: Int,
    val isFollowing: Boolean,
    /** The caller blocked this user. */
    val isBlocked: Boolean,
    val isSelf: Boolean,
    /** 1–3: place in last week's leaderboard top 3, worn this week (D§9). */
    val weeklyBadge: Int? = null,
)

/** One row of a followers / following list. */
data class UserSummary(
    val id: String,
    val username: String,
    val bio: String?,
    val avatarPuzzleId: String?,
    val isPremium: Boolean,
    /** The caller follows this user. */
    val isFollowing: Boolean,
    /** The row is the caller. */
    val isSelf: Boolean,
)

enum class FollowListKind(val apiPath: String) {
    FOLLOWERS("followers"),
    FOLLOWING("following");

    companion object {
        fun fromName(value: String?): FollowListKind = entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FOLLOWERS
    }
}

data class FollowPage(
    val users: List<UserSummary>,
    val hasMore: Boolean,
)

/**
 * A profile picture: a puzzle's solution drawn as pixels. [cells] are 0 (empty) or a 1-based index into
 * [colors] (ARGB).
 */
@Serializable
data class Avatar(
    val cells: List<List<Int>>,
    val colors: List<Long>,
    /** ARGB of the empty cells; null lets the screen's own colour through. */
    val background: Long? = null,
) {
    /**
     * Whether the picture reaches its edges (a photo, a scene) and should cover a round avatar, corners cut.
     * A lone subject keeps a margin instead, so nothing of it is lost.
     */
    val coversCircle: Boolean
        get() {
            if (cells.isEmpty()) return false
            val sides = listOf(cells.first(), cells.last(), cells.map { it.firstOrNull() ?: 0 }, cells.map { it.lastOrNull() ?: 0 })
            // On its own background one full side is enough: ground under a sky would show as a cut-off square.
            if (background != null && sides.any { side -> side.all { it > 0 } }) return true
            return sides.sumOf { side -> side.count { it > 0 } } >= sides.sumOf { it.size } * 0.7f
        }
}
