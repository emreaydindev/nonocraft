package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.model.LibraryPage

/** What the signed-in player liked, solved and published. */
interface LibraryRepository {
    suspend fun getCounts(): Resource<LibraryCounts>
    /** [ownerId] is the signed-in player's id; only [LibraryList.SHARED] needs it. */
    suspend fun getPage(list: LibraryList, ownerId: String, limit: Int, offset: Int): Resource<LibraryPage>
}
