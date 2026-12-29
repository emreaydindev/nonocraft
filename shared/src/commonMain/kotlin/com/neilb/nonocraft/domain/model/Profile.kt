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

    /**
     * What goes around the picture in a frame, out of [inks] (the colours as shown): its own background, or for
     * a picture that fills its board the colour most of its edge has. Null when the screen's own colour fits.
     */
    fun frameColor(inks: List<Long>): Long? = background ?: if (!coversCircle) null else {
        val edge = cells.first() + cells.last() + cells.mapNotNull { it.firstOrNull() } + cells.mapNotNull { it.lastOrNull() }
        edge.filter { it > 0 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.let { inks.getOrNull(it.key - 1) }
    }

    companion object {
        /** A drawing whose [argbs] start with the board's colour; a white board is a plain one. */
        fun ofDrawing(cells: List<List<Int>>, argbs: List<Long>) =
            Avatar(cells, argbs.drop(1).ifEmpty { listOf(0xFF000000) }, argbs.firstOrNull()?.takeIf { it != 0xFFFFFFFF })
    }
}
