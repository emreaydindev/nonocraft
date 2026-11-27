package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.SocialRepository

/** Posts a comment (trimmed, 1–[MAX_LENGTH] characters, as the server checks); returns its id. */
class PostComment(private val repository: SocialRepository) {
    suspend operator fun invoke(puzzleId: String, text: String): Resource<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return Resource.Error(ErrorCode.VALIDATION)
        return repository.createComment(puzzleId, trimmed)
    }

    companion object {
        const val MAX_LENGTH = 1000
    }
}
