package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Constants.Offline
import com.neilb.nonocraft.domain.repository.MonetizationRepository

/** Downloads are Pro (store or server wallet, whichever knows first; D§6). */
class OfflineAllowance(private val monetization: MonetizationRepository) {
    val isPro: Boolean get() = monetization.isPro.value
    /** False while neither the store nor the server has said whether the player is Pro (just after a launch, offline). */
    val isKnown: Boolean get() = monetization.isProKnown.value
    val limit: Int get() = if (isPro) Offline.DOWNLOADS_PRO else 0
}
