package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.FeedKind
import com.neilb.nonocraft.domain.model.FeedRange
import com.neilb.nonocraft.domain.model.Puzzle

interface FeedRepository {
    suspend fun getFeed(kind: FeedKind, range: FeedRange, limit: Int, offset: Int, handDrawnOnly: Boolean = false): Resource<List<Puzzle>>
}
