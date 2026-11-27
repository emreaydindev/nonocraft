package com.neilb.nonocraft.domain.use_case.profile

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.PublicProfile
import com.neilb.nonocraft.domain.repository.ProfileRepository

/** Any player's public profile with stats and the caller's follow / block state. */
class GetUserProfile(private val repository: ProfileRepository) {
    suspend operator fun invoke(userId: String): Resource<PublicProfile> = repository.getProfile(userId)
}
