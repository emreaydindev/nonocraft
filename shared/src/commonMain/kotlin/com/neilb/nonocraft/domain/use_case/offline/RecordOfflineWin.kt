package com.neilb.nonocraft.domain.use_case.offline

import com.neilb.nonocraft.domain.repository.CampaignRepository

/** A level won without a connection: the map moves on at once; the server's answer replaces it after the sync. */
class RecordOfflineWin(private val campaign: CampaignRepository) {
    /** The next open level, or null after the last one. */
    operator fun invoke(level: Int, rating: Int): Int? {
        campaign.recordWin(level, rating)
        return campaign.progress.value?.nextLevelAfter(level)
    }
}
