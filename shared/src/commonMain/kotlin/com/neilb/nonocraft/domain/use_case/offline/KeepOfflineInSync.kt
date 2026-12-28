package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Runs for the app's life: whenever the connection comes back, the network turns unmetered or Pro
 * changes, the queued results are sent and Pro's level bundle is refreshed.
 */
class KeepOfflineInSync(
    private val network: NetworkMonitor,
    private val monetization: MonetizationRepository,
    private val syncOfflineResults: SyncOfflineResults,
    private val refreshAutoDownloads: RefreshAutoDownloads,
) {
    suspend operator fun invoke() {
        combine(network.isOnline, network.isUnmetered, monetization.isPro, monetization.isProKnown) { online, unmetered, pro, known -> listOf(online, unmetered, pro, known) }
            .distinctUntilChanged()
            .collectLatest { (online) ->
                if (!online) return@collectLatest
                syncOfflineResults()
                refreshAutoDownloads()
            }
    }
}
