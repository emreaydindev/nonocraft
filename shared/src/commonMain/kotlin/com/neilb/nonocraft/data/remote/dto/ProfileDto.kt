package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /users/:id`. */
@Serializable
data class PublicProfileDto(
    val id: String,
    val username: String,
    val bio: String? = null,
    val avatarPuzzleId: String? = null,
    val isPremium: Boolean = false,
    val stars: Int = 0,
    val streakCount: Int = 0,
    val solvedPuzzles: Int = 0,
    val solvedDailies: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val postsCount: Int = 0,
    val likesCount: Int = 0,
    val isFollowing: Boolean = false,
    val isBlocked: Boolean = false,
    val isSelf: Boolean = false,
    /** 1–3: place in last week's top 3 (D§9). */
    val weeklyBadge: Int? = null,
)

/** A row of `GET /users/:id/followers` and `/following`. */
@Serializable
data class UserSummaryDto(
    val id: String,
    val username: String,
    val bio: String? = null,
    val avatarPuzzleId: String? = null,
    val isPremium: Boolean = false,
    val isFollowing: Boolean = false,
    val isSelf: Boolean = false,
)
