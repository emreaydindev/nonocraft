package com.neilb.nonocraft.domain.use_case.library

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.repository.LibraryRepository

/** One page of Liked, Solved or Shared, newest first; [ownerId] is the signed-in player. */
class GetLibraryPage(private val repository: LibraryRepository) {
    suspend operator fun invoke(list: LibraryList, ownerId: String, offset: Int): Resource<LibraryPage> =
        repository.getPage(list, ownerId, PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 20
    }
}
