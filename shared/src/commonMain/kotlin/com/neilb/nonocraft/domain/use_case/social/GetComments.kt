package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.repository.SocialRepository

/** One page of a puzzle's comments, newest first; the server leaves out deleted and blocked ones. */
class GetComments(private val repository: SocialRepository) {
    suspend operator fun invoke(puzzleId: String, offset: Int): Resource<List<Comment>> =
        repository.getComments(puzzleId, PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 30
    }
}
