package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toLeaderboardEntry
import com.neilb.nonocraft.data.remote.safeApiCallRaw
import com.neilb.nonocraft.data.remote.service.RankingApiService
import com.neilb.nonocraft.domain.model.LeaderboardPage
import com.neilb.nonocraft.domain.model.LeaderboardTab
import com.neilb.nonocraft.domain.repository.RankingRepository

class RankingRepositoryImpl(
    private val api: RankingApiService
) : RankingRepository {

    override suspend fun getLeaderboard(tab: LeaderboardTab, limit: Int, offset: Int): Resource<LeaderboardPage> =
        when (val result = safeApiCallRaw { api.getRanking(tab.period, tab.scope, limit, offset) }) {
            is Resource.Success -> {
                val response = result.data!!
                val board = response.data
                if (!response.success || board == null) {
                    Resource.Error(AppError(ErrorCode.UNKNOWN, detail = response.error))
                } else {
                    Resource.Success(
                        LeaderboardPage(
                            entries = board.items.map { it.toLeaderboardEntry() },
                            me = board.me?.toLeaderboardEntry(),
                            resetsAtMs = board.resetsAt,
                            hasMore = response.pagination?.hasMore ?: (board.items.size >= limit),
                        )
                    )
                }
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }
}
