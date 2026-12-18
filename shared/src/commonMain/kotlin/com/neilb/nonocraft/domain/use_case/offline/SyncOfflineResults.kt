package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.OfflineSyncSummary
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.repository.OfflineRepository

/**
 * Sends the queued offline results (D§6). When something applied, the wallet (a fail's crystal) and
 * the campaign progress (levels won offline) are reloaded so home and the map follow.
 */
class SyncOfflineResults(
    private val offline: OfflineRepository,
    private val economy: EconomyRepository,
    private val campaign: CampaignRepository,
    private val tokenManager: TokenManager,
) {
    suspend operator fun invoke(): Resource<OfflineSyncSummary> {
        if (offline.pendingResults.value.isEmpty() || !tokenManager.isLoggedIn) {
            return Resource.Success(OfflineSyncSummary(0, 0, offline.pendingResults.value.size, 0))
        }
        val r = offline.sync()
        if ((r.data?.applied ?: 0) > 0) {
            economy.refreshWallet()
            campaign.refresh()
        }
        return r
    }
}
