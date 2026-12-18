package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** A row of `GET /ranking` (and its `me`, and `GET /ranking/me`). [rank] is null while [stars] is 0 this period. */
@Serializable
data class RankingEntryDto(
    val id: String,
    val username: String,
    val avatarPuzzleId: String? = null,
    val isPremium: Boolean = false,
    val stars: Int = 0,
    val rank: Int? = null,
    /** 1–3: place in last week's top 3 (D§9). */
    val weeklyBadge: Int? = null,
    val isSelf: Boolean = false,
)

/** `GET /ranking?period=week|month|all&scope=global|following`; paging in the envelope. */
@Serializable
data class RankingBoardDto(
    val period: String = "week",
    val scope: String = "global",
    /** Epoch ms of the next reset; null for all-time. */
    val resetsAt: Long? = null,
    val items: List<RankingEntryDto> = emptyList(),
    val me: RankingEntryDto? = null,
)
