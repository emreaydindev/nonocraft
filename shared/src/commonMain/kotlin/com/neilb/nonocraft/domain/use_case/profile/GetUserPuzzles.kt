package com.neilb.nonocraft.domain.use_case.profile

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.repository.ProfileRepository

/** One page of a player's published puzzles, newest first. */
class GetUserPuzzles(private val repository: ProfileRepository) {
    suspend operator fun invoke(userId: String, offset: Int): Resource<LibraryPage> =
        repository.getPuzzles(userId, PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 20
    }
}
