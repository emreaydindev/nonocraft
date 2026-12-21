package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.SocialRepository

/** Deletes one of the player's own comments. */
class DeleteComment(private val repository: SocialRepository) {
    suspend operator fun invoke(commentId: String, puzzleId: String): Resource<Unit> = repository.deleteComment(commentId, puzzleId)
}
