package com.neilb.nonocraft.domain.use_case.monetization

import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.domain.repository.AdsRepository

/**
 * The win screen was closed: maybe an interstitial (D§11). Returns the install's win count
 * (1 = first win, when iOS asks for App Tracking Transparency).
 */
class AfterWinDismissed(private val ads: AdsRepository, private val push: PushStateStore) {
    suspend operator fun invoke(isDaily: Boolean): Int {
        // The first daily solve is when the app asks for notifications (D§7).
        if (isDaily) push.markPromptDue()
        return ads.afterWinDismissed(isDaily)
    }
}
