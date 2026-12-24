package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

import com.neilb.nonocraft.common.Constants.Economy

/** Game modes (DECISIONS.md §2). Colored is offered only for puzzles with ≥ 2 colours. */
enum class GameMode {
    CLASSIC, HARDCORE, COLORED;

    /** Name on the wire (`classic`, `hardcore`, `colored`). */
    val apiName: String get() = name.lowercase()

    companion object {
        fun fromApi(value: String?): GameMode = entries.firstOrNull { it.apiName == value?.lowercase() } ?: CLASSIC
    }
}

/**
 * The player's wallet (DECISIONS.md §1). Times are epoch millis on the device clock, already
 * corrected by the server offset, so the refill countdown can tick locally.
 */
@Serializable
data class Wallet(
    val crystals: Int,
    val crystalCap: Int = Economy.CRYSTAL_CAP,
    val unlimitedCrystals: Boolean = false,
    /** When the next crystal arrives; null when the pool is full or the player is Pro. */
    val nextCrystalAtMillis: Long? = null,
    val refillSeconds: Int = Economy.CRYSTAL_REFILL_MINUTES * 60,
    val hints: Int,
    val unlimitedHints: Boolean = false,
    val freeHintCap: Int = Economy.FREE_HINT_CAP,
    val streakFreezes: Int = 0,
    val streakFreezeCap: Int = Economy.STREAK_FREEZE_CAP_FREE,
    val streakCount: Int = 0,
    val isPro: Boolean = false,
    val rewardedAdsLeft: Int = 0,
) {
    val canStartOnlinePuzzle: Boolean get() = unlimitedCrystals || crystals > 0

    /** Seconds until the next crystal, or null when no refill is running. */
    fun secondsUntilNextCrystal(nowMillis: Long): Long? {
        if (unlimitedCrystals || crystals >= crystalCap) return null
        val next = nextCrystalAtMillis ?: return null
        return ((next - nowMillis + 999) / 1000).coerceAtLeast(0)
    }

    /** Applies refills that came due by [nowMillis] (mirrors the server; it stays authoritative). */
    fun settled(nowMillis: Long): Wallet {
        if (unlimitedCrystals || crystals >= crystalCap) return copy(nextCrystalAtMillis = null)
        var next = nextCrystalAtMillis ?: return this
        var c = crystals
        val step = refillSeconds * 1000L
        while (next <= nowMillis && c < crystalCap) {
            c++
            next += step
        }
        return copy(crystals = c, nextCrystalAtMillis = if (c >= crystalCap) null else next)
    }
}

/** A server play session: the hearts allowed and what this puzzle may still use. */
data class PlaySession(
    val id: String,
    val mode: GameMode,
    val hearts: Int,
    val heartsTotal: Int,
    val revivesUsed: Int,
    val revivesAllowed: Int,
    val reviveNeedsAd: Boolean,
    val hintsAllowed: Boolean,
    val isPro: Boolean,
    val puzzleId: String? = null,
    /** False once the session was completed, failed or abandoned. */
    val isActive: Boolean = true,
) {
    val canRevive: Boolean get() = revivesUsed < revivesAllowed
}

data class SessionResult(
    /** 1–3 stars for this solve. */
    val rating: Int,
    val bestRating: Int,
    val isNewBest: Boolean,
    /** Ranking stars added (only the improvement on the best result counts). */
    val starsEarned: Int,
    val totalStars: Int,
    val streakCount: Int? = null,
    val freezeEarned: Boolean = false,
    /** Campaign levels only. */
    val campaign: CampaignWin? = null,
)

data class FailResult(val crystalsLost: Int, val wallet: Wallet?)

data class HintResult(
    val row: Int,
    val col: Int,
    /** 0 = the cell is empty (mark a cross), > 0 = fill with this colour. */
    val value: Int,
    val hintsLeft: Int,
    val unlimited: Boolean,
)

/** Display-side rules from DECISIONS.md §1; the server decides what counts. */
object EconomyRules {
    fun heartsFor(mode: GameMode, isPro: Boolean): Int = when {
        mode == GameMode.HARDCORE -> Economy.HEARTS_HARDCORE
        isPro -> Economy.HEARTS_PRO
        else -> Economy.HEARTS_FREE
    }

    /** 1 = solved, 2 = ≤ 1 mistake, 3 = no mistakes and no hints; Hardcore solves are always 3. */
    fun rating(mode: GameMode, mistakes: Int, hintsUsed: Int): Int = when {
        mode == GameMode.HARDCORE -> 3
        mistakes == 0 && hintsUsed == 0 -> 3
        mistakes <= 1 -> 2
        else -> 1
    }

    /** Hardcore fails on the first mistake; otherwise the puzzle fails when hearts reach 0. */
    fun isOutOfHearts(mode: GameMode, heartsTotal: Int, mistakes: Int): Boolean =
        if (mode == GameMode.HARDCORE) mistakes > 0 else mistakes >= heartsTotal

    /** What "Choose a mode" offers: a coloured puzzle is always played in its colours, so never Classic (D§2). */
    fun modesFor(colourCount: Int): List<GameMode> = listOf(if (colourCount >= 2) GameMode.COLORED else GameMode.CLASSIC, GameMode.HARDCORE)

    fun colourCount(grid: List<List<Int>>): Int = grid.flatten().filter { it > 0 }.toSet().size
}
