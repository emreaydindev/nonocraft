package com.neilb.nonocraft.domain.use_case.user

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.UserRepository

/** Follows ([follow] true) or unfollows a user (`POST` / `DELETE /users/:id/follow`). */
class SetFollowing(private val repository: UserRepository) {
    suspend operator fun invoke(userId: String, follow: Boolean): Resource<Unit> =
        if (follow) repository.followUser(userId) else repository.unfollowUser(userId)
}
