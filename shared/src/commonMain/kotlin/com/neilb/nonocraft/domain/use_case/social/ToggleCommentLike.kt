package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.CommentLikeResult
import com.neilb.nonocraft.domain.repository.SocialRepository

/** Likes or unlikes a comment (the server toggles); returns the server's state and count. */
class ToggleCommentLike(private val repository: SocialRepository) {
    suspend operator fun invoke(commentId: String): Resource<CommentLikeResult> = repository.toggleCommentLike(commentId)
}
