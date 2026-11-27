package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.SocialRepository

/**
 * Blocks ([blocked] true) or unblocks a user (`POST` / `DELETE /users/:id/block`). A block hides their
 * puzzles and comments both ways and drops follows both ways (DECISIONS.md §12).
 */
class SetBlocked(private val repository: SocialRepository) {
    suspend operator fun invoke(userId: String, blocked: Boolean): Resource<Unit> = repository.setBlocked(userId, blocked)
}
