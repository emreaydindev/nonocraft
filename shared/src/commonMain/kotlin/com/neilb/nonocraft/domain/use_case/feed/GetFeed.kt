package com.neilb.nonocraft.domain.use_case.feed

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.FeedKind
import com.neilb.nonocraft.domain.model.FeedRange
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.FeedRepository

/** One page of an Explore tab (D§10). Following needs a signed-in player (`UNAUTHORIZED` otherwise). [handDrawnOnly] leaves out AI and photo drawings. */
class GetFeed(private val repository: FeedRepository) {
    suspend operator fun invoke(kind: FeedKind, range: FeedRange, offset: Int, limit: Int = PAGE_SIZE, handDrawnOnly: Boolean = false): Resource<List<Puzzle>> =
        repository.getFeed(kind, range, limit, offset, handDrawnOnly)

    companion object {
        const val PAGE_SIZE = 20
    }
}
