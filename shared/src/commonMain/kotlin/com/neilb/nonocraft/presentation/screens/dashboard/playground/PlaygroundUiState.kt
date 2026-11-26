package com.neilb.nonocraft.presentation.screens.dashboard.playground

import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.domain.model.User

data class PlaygroundUiState(
    val userSection: SectionState<User> = SectionState.Loading,
    /** Guests have an empty username; the UI shows its own localized "Guest". */
    val isGuest: Boolean = false,
    /** False until the server wallet arrives, and for guests (no server account yet): hide the counters. */
    val hasWallet: Boolean = false,
    val crystals: Int = 0,
    val crystalCap: Int = Constants.Economy.CRYSTAL_CAP,
    /** Pro: no crystal counter or timer (DECISIONS.md §1). */
    val unlimitedCrystals: Boolean = false,
    /** Seconds until the next crystal, ticking locally; null when full, Pro or unknown. */
    val crystalRefillSecondsLeft: Long? = null,
    val hints: Int = 0,
    val unlimitedHints: Boolean = false,
    val isPro: Boolean = false,
    /** Today's daily is solved (from `GET /daily/days`). */
    val isDailySolved: Boolean = false,
    /**
     * The home strip's days (`yyyy-MM-dd`, local date) and how each looks; a day that isn't here is
     * [DailyDayStatus.UNKNOWN] (not loaded yet, offline, or no daily). Past days are Pro (D§7).
     */
    val dailyStatus: Map<String, DailyDayStatus> = emptyMap(),
    /** Current streak and the auto-applied freezes in stock (D§7); from the wallet. */
    val streakCount: Int = 0,
    val streakFreezes: Int = 0,
    val streakFreezeCap: Int = 0,
    // TODO: demo values until the level and draft features are connected (S2).
    val currentLevelNumber: Int = 3,
    val hasDraft: Boolean = true,
    /** Board side length; the UI formats it (e.g. "10×10"). */
    val draftSize: Int = 10,
    val draftProgress: Int = 60,
) {
    val username: String get() = (userSection as? SectionState.Success)?.data?.username.orEmpty()
    val stars: Int get() = (userSection as? SectionState.Success)?.data?.stars ?: 0

    /** A free player at 0 crystals can't start campaign, daily or community puzzles (D§1). */
    val isOutOfCrystals: Boolean get() = hasWallet && !unlimitedCrystals && crystals <= 0

    /** Whole minutes left on the refill timer, rounded up (for compact labels). */
    val crystalRefillMinutes: Int get() = crystalRefillSecondsLeft?.let { ((it + 59) / 60).toInt() } ?: 0

    /** A past day opens for Pro only; everyone else gets the paywall (D§7). */
    val canOpenPastDailies: Boolean get() = isPro

    fun dailyStatusOf(date: String): DailyDayStatus = dailyStatus[date] ?: DailyDayStatus.UNKNOWN

    /** Campaign levels are stored as "level-001", "level-002", ... */
    val currentLevelId: String get() = "level-" + currentLevelNumber.toString().padStart(3, '0')
}

sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>
    data class Success<T>(val data: T) : SectionState<T>
    data class Error(val code: ErrorCode) : SectionState<Nothing>
}
