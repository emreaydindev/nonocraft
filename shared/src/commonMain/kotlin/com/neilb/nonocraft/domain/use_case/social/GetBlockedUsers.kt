package com.neilb.nonocraft.domain.use_case.social

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.BlockedUser
import com.neilb.nonocraft.domain.repository.SocialRepository

/** A page of the users the player blocked, newest first. */
class GetBlockedUsers(private val repository: SocialRepository) {
    suspend operator fun invoke(offset: Int): Resource<List<BlockedUser>> = repository.getBlockedUsers(PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 50
    }
}
