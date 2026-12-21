package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: String,
    val email: String,
    val username: String,
    val bio: String?,
    val avatarPuzzleId: String?,
    val isPremium: Boolean,
    val emailVerified: Boolean,
    /** A silent guest account (D§12): plays and earns, but social actions ask to sign in. */
    val isAnonymous: Boolean = false,
    val stars: Int,
    val streakCount: Int,
    val solvedPuzzles: Int,
    val solvedDailies: Int,
    val followersCount: Int,
    val followingCount: Int,
    val postsCount: Int,
    /** Likes received on the user's published puzzles. */
    val likesCount: Int = 0,
    /** 1–3: place in last week's leaderboard top 3, worn this week (D§9). */
    val weeklyBadge: Int? = null,
)

data class AuthResult(
    val accessToken: String,
    val refreshToken: String,
    val user: User?,
    val guestOutcome: GuestOutcome? = null,
)

/** What a sign-in did with the guest account the player had (D§12). */
enum class GuestOutcome {
    /** Signed up from the guest: same account, now registered. */
    UPGRADED,
    /** Logged into an existing account: the guest's progress was merged into it. */
    MERGED;

    companion object {
        fun from(value: String?): GuestOutcome? = when (value) {
            "upgraded" -> UPGRADED
            "merged" -> MERGED
            else -> null
        }
    }
}

/** The id of a registered account; null for a silent guest (D§12), who gets the sign-in prompt for social actions. */
fun User.registeredId(): String? = id.takeUnless { isAnonymous }
