package com.neilb.nonocraft.presentation.screens.dashboard.playground

import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.DailyAccess
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.domain.model.GameDraft
import com.neilb.nonocraft.domain.model.GameMode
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
    /** The device's local date (`yyyy-MM-dd`); moves on at midnight while home is open. */
    val today: String = "",
    /** Today's daily is solved (from `GET /daily/days`). */
    val isDailySolved: Boolean = false,
    /** Not known yet whether today's daily is solved: show neither Play nor "Solved" for that moment. */
    val isDailyLoading: Boolean = true,
    /**
     * The home strip's days (`yyyy-MM-dd`, local date) and how each looks; a day that isn't here is
     * [DailyDayStatus.UNKNOWN] (not loaded yet, offline, or no daily). See [canPlayDaily].
     */
    val dailyStatus: Map<String, DailyDayStatus> = emptyMap(),
    /** Current streak and the auto-applied freezes in stock (D§7); from the wallet. */
    val streakCount: Int = 0,
    val streakFreezes: Int = 0,
    val streakFreezeCap: Int = 0,
    /**
     * The campaign's current level from `GET /puzzles/levels/progress` (D§8); null while it loads or
     * when it failed. Guests (no server account yet) start on level 1.
     */
    val currentLevelNumber: Int? = null,
    /** Board side of the current level, when known. */
    val currentLevelSize: Int? = null,
    /** Every campaign level is solved. */
    val isCampaignFinished: Boolean = false,
    /** The unfinished game on this device; the resume card shows only with one. */
    val draft: GameDraft? = null,
) {
    val username: String get() = (userSection as? SectionState.Success)?.data?.username.orEmpty()
    val stars: Int get() = (userSection as? SectionState.Success)?.data?.stars ?: 0

    /** A free player at 0 crystals can't start campaign, daily or community puzzles (D§1). */
    val isOutOfCrystals: Boolean get() = hasWallet && !unlimitedCrystals && crystals <= 0

    /** Whole minutes left on the refill timer, rounded up (for compact labels). */
    val crystalRefillMinutes: Int get() = crystalRefillSecondsLeft?.let { ((it + 59) / 60).toInt() } ?: 0

    /** Today and the last five days open for everyone, older ones with Pro; else the paywall (D§7). */
    fun canPlayDaily(date: String): Boolean = DailyAccess.canPlay(date, today, isPro)

    fun dailyStatusOf(date: String): DailyDayStatus = dailyStatus[date] ?: DailyDayStatus.UNKNOWN

    /** The level card's game id, or null when there is no level to play (unknown or all solved). */
    val currentLevelId: String? get() = currentLevelNumber?.takeUnless { isCampaignFinished }?.let(CampaignProgress::puzzleIdOf)

    val hasDraft: Boolean get() = draft != null
    /** The draft's game id; the resume row opens it (it may be a different game than the level). */
    val draftGameId: String? get() = draft?.gameId
    /** The level button reads "Continue" when the draft is that level, else "Start". */
    val isDraftOfCurrentLevel: Boolean get() = draft != null && draft.gameId == currentLevelId
    /** The draft's mode ([GameMode.apiName]); resuming opens the game in it with the resume flag. */
    val draftMode: String get() = draft?.gameMode?.apiName ?: GameMode.CLASSIC.apiName
    val draftSize: Int get() = draft?.size ?: 0
    val draftProgress: Int get() = draft?.progressPercent ?: 0
}

sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>
    data class Success<T>(val data: T) : SectionState<T>
    data class Error(val code: ErrorCode) : SectionState<Nothing>
}
