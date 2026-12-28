package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Constants.Offline
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.domain.repository.OfflineRepository

/**
 * Pro: the next 50 campaign levels and today's daily, fetched on Wi-Fi only unless the player asks
 * ([invoke] with `force`, D§6). Losing Pro drops them. Returns how many of them the device holds afterwards.
 */
class RefreshAutoDownloads(
    private val offline: OfflineRepository,
    private val network: NetworkMonitor,
    private val allowance: OfflineAllowance,
    private val tokenManager: TokenManager,
    private val dailies: DailyRepository,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(force: Boolean = false): Resource<Int> {
        if (!tokenManager.isLoggedIn) return Resource.Success(autoCount())
        if (!allowance.isPro) {
            // Not Pro yet isn't the same as Pro lost: a launch must not delete the levels saved for offline.
            if (allowance.isKnown) offline.clearAuto()
            return if (force) Resource.Error(ErrorCode.PREMIUM_REQUIRED) else Resource.Success(autoCount())
        }
        if (!force && (!network.isOnline.value || !network.isUnmetered.value)) return Resource.Success(autoCount())
        val today = time.localDate()
        if (offline.getDaily(today) == null) dailies.getToday().data?.takeIf { it.dailyDate == today }?.let(offline::saveAuto)
        return offline.refreshAutoLevels(Offline.AUTO_LEVELS_PRO)
    }

    private fun autoCount() = offline.downloads.value.count { it.isAuto }
}
