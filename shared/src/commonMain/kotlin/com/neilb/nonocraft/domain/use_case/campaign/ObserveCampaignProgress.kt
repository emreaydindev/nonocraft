package com.neilb.nonocraft.domain.use_case.campaign

import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.repository.CampaignRepository
import kotlinx.coroutines.flow.StateFlow

/** The last loaded campaign progress; a win reloads it, so home follows without its own call. */
class ObserveCampaignProgress(private val repository: CampaignRepository) {
    operator fun invoke(): StateFlow<CampaignProgress?> = repository.progress
}
