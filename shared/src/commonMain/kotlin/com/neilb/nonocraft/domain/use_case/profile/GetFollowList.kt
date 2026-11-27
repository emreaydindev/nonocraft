package com.neilb.nonocraft.domain.use_case.profile

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.FollowPage
import com.neilb.nonocraft.domain.repository.ProfileRepository

/** One page of who follows a player, or whom they follow, newest first. */
class GetFollowList(private val repository: ProfileRepository) {
    suspend operator fun invoke(userId: String, kind: FollowListKind, offset: Int): Resource<FollowPage> =
        repository.getFollowList(userId, kind, PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 30
    }
}
