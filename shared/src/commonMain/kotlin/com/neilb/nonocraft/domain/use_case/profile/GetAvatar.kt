package com.neilb.nonocraft.domain.use_case.profile

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.repository.ProfileRepository

/** A player's avatar (their chosen puzzle drawn as pixels), cached after the first load. */
class GetAvatar(private val repository: ProfileRepository) {
    suspend operator fun invoke(puzzleId: String): Resource<Avatar> = repository.getAvatar(puzzleId)
}
