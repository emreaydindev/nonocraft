package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Constants.Offline
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.domain.repository.OfflineRepository

/**
 * Pro: the next 50 campaign levels, fetched on Wi-Fi only (D§6). Losing Pro drops them. Returns
 * how many auto levels the device holds afterwards.
 */
class RefreshAutoDownloads(
    private val offline: OfflineRepository,
    private val network: NetworkMonitor,
    private val allowance: OfflineAllowance,
    private val tokenManager: TokenManager,
) {
    suspend operator fun invoke(): Resource<Int> {
        if (!tokenManager.isLoggedIn) return Resource.Success(autoCount())
        if (!allowance.isPro) {
            offline.clearAuto()
            return Resource.Success(0)
        }
        if (!network.isOnline.value || !network.isUnmetered.value) return Resource.Success(autoCount())
        return offline.refreshAutoLevels(Offline.AUTO_LEVELS_PRO)
    }

    private fun autoCount() = offline.downloads.value.count { it.isAuto }
}
