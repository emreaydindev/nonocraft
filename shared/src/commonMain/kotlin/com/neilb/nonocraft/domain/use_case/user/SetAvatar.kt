package com.neilb.nonocraft.domain.use_case.user

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.UserRepository

/** Makes a puzzle the player's avatar. */
class SetAvatar(private val repository: UserRepository) {
    suspend operator fun invoke(puzzleId: String): Resource<Unit> = repository.setAvatar(puzzleId)
}
