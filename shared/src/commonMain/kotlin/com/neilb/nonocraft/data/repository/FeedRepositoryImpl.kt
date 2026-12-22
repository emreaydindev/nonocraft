package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.FeedApiService
import com.neilb.nonocraft.domain.model.FeedKind
import com.neilb.nonocraft.domain.model.FeedRange
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.FeedRepository

class FeedRepositoryImpl(
    private val api: FeedApiService
) : FeedRepository {
    override suspend fun getFeed(kind: FeedKind, range: FeedRange, limit: Int, offset: Int, handDrawnOnly: Boolean): Resource<List<Puzzle>> =
        when (val result = safeApiCall { api.getFeed(kind.path, range.apiValue, limit, offset, handDrawnOnly) }) {
            is Resource.Success -> Resource.Success(result.data.orEmpty().map { it.toPuzzle() })
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }
}
