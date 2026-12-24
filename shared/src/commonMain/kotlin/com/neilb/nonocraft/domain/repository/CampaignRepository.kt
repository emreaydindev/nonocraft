package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.CampaignProgress
import kotlinx.coroutines.flow.StateFlow

interface CampaignRepository {
    /** The last progress loaded from the server; null before the first load and after sign-out. */
    val progress: StateFlow<CampaignProgress?>

    /** Loads the progress from the server and publishes it to [progress]. */
    suspend fun refresh(): Resource<CampaignProgress>

    /** Counts a win the server doesn't know yet, until the next [refresh]. */
    fun recordWin(level: Int, rating: Int)

    /** What the solved levels look like, by level number; filled one chapter at a time by [loadSolvedArt]. */
    val solvedArt: StateFlow<Map<Int, Avatar>>

    suspend fun loadSolvedArt(chapter: Int): Resource<Unit>

    fun clear()
}
