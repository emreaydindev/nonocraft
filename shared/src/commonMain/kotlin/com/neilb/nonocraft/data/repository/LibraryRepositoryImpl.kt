package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.data.local.SessionCache
import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.PuzzleDto
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.safeApiCallRaw
import com.neilb.nonocraft.data.remote.service.LibraryApiService
import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.repository.LibraryRepository

class LibraryRepositoryImpl(private val api: LibraryApiService, private val saved: SessionCache? = null) : LibraryRepository {

    override suspend fun getCounts(): Resource<LibraryCounts> =
        when (val result = safeApiCall { api.getCounts() }) {
            is Resource.Success -> result.data?.let { Resource.Success(LibraryCounts(it.liked, it.solved, it.shared, it.dailies).also { counts -> saved?.libraryCounts = counts }) }
                ?: Resource.Error(ErrorCode.UNKNOWN)
            // Offline: the last known counts.
            is Resource.Error -> saved?.libraryCounts?.takeIf { result.error.code == ErrorCode.NETWORK }?.let { Resource.Success(it) } ?: Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun getPage(list: LibraryList, ownerId: String, limit: Int, offset: Int): Resource<LibraryPage> {
        val result = safeApiCallRaw {
            when (list) {
                LibraryList.LIKED -> api.getLiked(limit, offset)
                LibraryList.SOLVED -> api.getSolved(limit, offset)
                LibraryList.SHARED -> api.getUserPuzzles(ownerId, limit, offset)
            }
        }
        return when (result) {
            is Resource.Success -> result.data!!.toPage(list, limit)
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }
    }

    private fun ApiResponse<List<PuzzleDto>>.toPage(list: LibraryList, limit: Int): Resource<LibraryPage> {
        if (!success) return Resource.Error(AppError(ErrorCode.UNKNOWN, detail = error))
        val items = data.orEmpty()
        // The owner's list also holds private puzzles and server drafts; Shared is what they published.
        val shown = if (list == LibraryList.SHARED) items.filter { it.type == PUBLISHED_TYPE && it.isPublic != false } else items
        return Resource.Success(LibraryPage(shown.map { it.toPuzzle() }, hasMore = pagination?.hasMore ?: (items.size >= limit)))
    }

    private companion object {
        const val PUBLISHED_TYPE = "community"
    }
}
