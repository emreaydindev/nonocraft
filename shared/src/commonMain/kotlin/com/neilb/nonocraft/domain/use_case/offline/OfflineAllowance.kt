package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Constants.Offline
import com.neilb.nonocraft.domain.repository.MonetizationRepository

/** Downloads are Pro (store or server wallet, whichever knows first; D§6). */
class OfflineAllowance(private val monetization: MonetizationRepository) {
    val isPro: Boolean get() = monetization.isPro.value
    val limit: Int get() = if (isPro) Offline.DOWNLOADS_PRO else 0
}
