package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** GET economy/wallet (DECISIONS.md §1). Times are ISO-8601 UTC. */
@Serializable
data class WalletDto(
    val crystals: Int = 0,
    val crystalCap: Int = 5,
    val unlimitedCrystals: Boolean = false,
    val nextCrystalAt: String? = null,
    val crystalRefillSeconds: Int = 1800,
    val hints: Int = 0,
    val unlimitedHints: Boolean = false,
    val freeHintCap: Int = 5,
    val streakFreezes: Int = 0,
    val streakFreezeCap: Int = 2,
    val streakCount: Int = 0,
    val isPro: Boolean = false,
    val rewardedAds: RewardedAdsDto = RewardedAdsDto(),
    val serverTime: String? = null,
)

@Serializable
data class RewardedAdsDto(val remainingToday: Int = 0, val dailyCap: Int = 0)

@Serializable
data class StartSessionRequest(val mode: String, val localDate: String? = null)

/** POST puzzles/{id}/play and GET sessions/{id}. */
@Serializable
data class SessionDto(
    val sessionId: String,
    val puzzleId: String? = null,
    val mode: String = "classic",
    val hearts: Int = 3,
    val heartsTotal: Int = 3,
    val revivesUsed: Int = 0,
    val revivesAllowed: Int = 0,
    val reviveNeedsAd: Boolean = true,
    val hintsAllowed: Boolean = true,
    val hintsUsed: Int = 0,
    val status: String = "active",
    val isPro: Boolean = false,
    val wallet: WalletDto? = null,
)

@Serializable
data class CompleteSessionRequest(val timeSeconds: Long, val mistakes: Int)

@Serializable
data class CompletionDto(
    val sessionId: String? = null,
    val rating: Int,
    val bestRating: Int = 0,
    val isNewBest: Boolean = false,
    val starsEarned: Int = 0,
    val totalStars: Int = 0,
    val daily: DailyResultDto? = null,
    /** Set for campaign levels: the chapter bonus and unlock (D§8). */
    val campaign: CampaignWinDto? = null,
)

@Serializable
data class DailyResultDto(val streakCount: Int = 0, val streakFreezes: Int = 0, val freezeEarned: Boolean = false)

@Serializable
data class FailSessionRequest(val timeSeconds: Long, val mistakes: Int)

@Serializable
data class FailResultDto(val sessionId: String? = null, val crystalsLost: Int = 0, val wallet: WalletDto? = null)

/** [adRef]: the ref of a claimed revive ad (free players); Pro sends none. */
@Serializable
data class ReviveRequest(val adRef: String? = null)

@Serializable
data class AdClaimRequest(val ref: String, val kind: String)

/** `status`: granted | at_cap | daily_cap | pending. */
@Serializable
data class AdClaimDto(
    val status: String,
    val kind: String? = null,
    val ref: String? = null,
    val wallet: WalletDto? = null,
)

@Serializable
data class HintRequest(val cells: List<List<Int>>)

@Serializable
data class HintDto(
    val row: Int,
    val col: Int,
    val value: Int,
    val hintsLeft: Int = 0,
    val unlimitedHints: Boolean = false,
    val hintsUsed: Int = 0,
)
