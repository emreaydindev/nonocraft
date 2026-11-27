package com.neilb.nonocraft.domain.use_case.library

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.repository.LibraryRepository

/** Counts for the Library tiles (liked, solved, shared, dailies); needs a signed-in player. */
class GetLibraryCounts(private val repository: LibraryRepository) {
    suspend operator fun invoke(): Resource<LibraryCounts> = repository.getCounts()
}
