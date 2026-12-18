package com.neilb.nonocraft.domain.use_case.ranking

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LeaderboardPage
import com.neilb.nonocraft.domain.model.LeaderboardTab
import com.neilb.nonocraft.domain.repository.RankingRepository

/** One page of a leaderboard tab (D§9), with the caller's own row. */
class GetLeaderboard(private val repository: RankingRepository) {
    suspend operator fun invoke(tab: LeaderboardTab, offset: Int): Resource<LeaderboardPage> =
        repository.getLeaderboard(tab, PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 30
    }
}
