package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.domain.repository.AdsRepository

/**
 * The win screen was closed: maybe an interstitial (D§11). Returns the install's win count
 * (1 = first win, when iOS asks for App Tracking Transparency).
 */
class AfterWinDismissed(private val ads: AdsRepository) {
    suspend operator fun invoke(isDaily: Boolean): Int = ads.afterWinDismissed(isDaily)
}
