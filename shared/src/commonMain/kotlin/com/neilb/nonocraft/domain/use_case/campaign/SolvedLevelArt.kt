package com.neilb.nonocraft.domain.use_case.campaign

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.repository.CampaignRepository
import kotlinx.coroutines.flow.StateFlow

/** Pictures of the solved levels, by level number, for the chapter map. */
class ObserveSolvedArt(private val repository: CampaignRepository) {
    operator fun invoke(): StateFlow<Map<Int, Avatar>> = repository.solvedArt
}

/** Loads one chapter's pictures into [ObserveSolvedArt]. */
class LoadSolvedArt(private val repository: CampaignRepository) {
    suspend operator fun invoke(chapter: Int): Resource<Unit> = repository.loadSolvedArt(chapter)
}
