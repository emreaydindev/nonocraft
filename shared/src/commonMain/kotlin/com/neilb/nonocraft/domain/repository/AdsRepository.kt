package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.domain.platform.RewardedAdOutcome

/** Rewarded and interstitial ads (DECISIONS.md §11). Never for Pro. */
interface AdsRepository {
    /** Counts the launch (no interstitial in the first session) and starts consent + the SDK. */
    fun start()

    /** Rewarded ads can be offered: not Pro and the SDK may request ads. */
    val rewardedAvailable: Boolean

    val isPrivacyOptionsRequired: Boolean

    suspend fun showPrivacyOptions()

    suspend fun showRewarded(userId: String, customData: String): RewardedAdOutcome

    /**
     * After a win screen is dismissed: records the win and shows an interstitial when the D§11
     * rules allow. Returns how many wins this install has (1 = the first win, for the iOS ATT prompt).
     */
    suspend fun afterWinDismissed(isDaily: Boolean): Int
}
