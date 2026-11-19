package com.neilb.nonocraft.presentation.screens.dashboard.playground

import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.ErrorCode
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
    // TODO: demo values until the daily and level features are connected to the API.
    val isDailySolved: Boolean = false,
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

    /** Campaign levels are stored as "level-001", "level-002", ... */
    val currentLevelId: String get() = "level-" + currentLevelNumber.toString().padStart(3, '0')
}

sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>
    data class Success<T>(val data: T) : SectionState<T>
    data class Error(val code: ErrorCode) : SectionState<Nothing>
}
