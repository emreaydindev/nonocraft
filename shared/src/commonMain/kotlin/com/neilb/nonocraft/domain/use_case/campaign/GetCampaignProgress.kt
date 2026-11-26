package com.neilb.nonocraft.domain.use_case.campaign

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.repository.CampaignRepository

/** Reloads the campaign progress from the server (current level, best ratings). */
class GetCampaignProgress(private val repository: CampaignRepository) {
    suspend operator fun invoke(): Resource<CampaignProgress> = repository.refresh()
}
