package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LeaderboardPage
import com.neilb.nonocraft.domain.model.LeaderboardTab

interface RankingRepository {
    suspend fun getLeaderboard(tab: LeaderboardTab, limit: Int, offset: Int): Resource<LeaderboardPage>
}
