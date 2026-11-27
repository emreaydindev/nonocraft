package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toPublicProfile
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.mapper.toUserSummary
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.safeApiCallRaw
import com.neilb.nonocraft.data.remote.service.ProfileApiService
import com.neilb.nonocraft.data.remote.service.PuzzleApiService
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.FollowPage
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.model.PublicProfile
import com.neilb.nonocraft.domain.repository.ProfileRepository
import com.neilb.nonocraft.presentation.mapper.hexToArgb
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ProfileRepositoryImpl(
    private val api: ProfileApiService,
    private val puzzleApi: PuzzleApiService,
) : ProfileRepository {

    /** Avatar puzzles already drawn; an avatar's puzzle doesn't change, so this never expires. */
    private val avatars = mutableMapOf<String, Avatar>()
    private val avatarLock = Mutex()

    override suspend fun getProfile(userId: String): Resource<PublicProfile> =
        when (val result = safeApiCall { api.getProfile(userId) }) {
            is Resource.Success -> result.data?.let { Resource.Success(it.toPublicProfile()) } ?: Resource.Error(ErrorCode.UNKNOWN)
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun getPuzzles(userId: String, limit: Int, offset: Int): Resource<LibraryPage> =
        when (val result = safeApiCallRaw { api.getPuzzles(userId, limit, offset) }) {
            is Resource.Success -> {
                val response = result.data!!
                if (!response.success) {
                    Resource.Error(AppError(ErrorCode.UNKNOWN, detail = response.error))
                } else {
                    val items = response.data.orEmpty()
                    // The owner's list also holds their private puzzles; the profile shows what everyone sees.
                    val shown = items.filter { it.isPublic != false }
                    Resource.Success(LibraryPage(shown.map { it.toPuzzle() }, hasMore = response.pagination?.hasMore ?: (items.size >= limit)))
                }
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun getFollowList(userId: String, kind: FollowListKind, limit: Int, offset: Int): Resource<FollowPage> =
        when (val result = safeApiCallRaw { api.getFollowList(userId, kind.apiPath, limit, offset) }) {
            is Resource.Success -> {
                val response = result.data!!
                if (!response.success) {
                    Resource.Error(AppError(ErrorCode.UNKNOWN, detail = response.error))
                } else {
                    val items = response.data.orEmpty()
                    Resource.Success(FollowPage(items.map { it.toUserSummary() }, hasMore = response.pagination?.hasMore ?: (items.size >= limit)))
                }
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun getAvatar(puzzleId: String): Resource<Avatar> {
        avatarLock.withLock { avatars[puzzleId] }?.let { return Resource.Success(it) }
        return when (val result = safeApiCall { puzzleApi.getPuzzleById(puzzleId) }) {
            is Resource.Success -> {
                val puzzle = result.data?.toPuzzle() ?: return Resource.Error(ErrorCode.UNKNOWN)
                if (puzzle.grid.isEmpty()) return Resource.Error(ErrorCode.UNKNOWN)
                val avatar = Avatar(
                    cells = puzzle.grid,
                    colors = puzzle.paletteHex.map { it.hexToArgb() ?: FALLBACK_COLOR }.ifEmpty { listOf(FALLBACK_COLOR) },
                )
                avatarLock.withLock { avatars[puzzleId] = avatar }
                Resource.Success(avatar)
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }
    }

    private companion object {
        const val FALLBACK_COLOR = 0xFF00FFCC
    }
}
