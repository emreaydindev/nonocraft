package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.mapper.toUser
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.safeApiCallRaw
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.remote.dto.AvatarDrawing
import com.neilb.nonocraft.data.remote.dto.AvatarDrawingRequest
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleGrid
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.repository.UserRepository

class UserRepositoryImpl(
    private val api: UserApiService,
    private val tokens: TokenManager? = null,
) : UserRepository {

    override suspend fun getMyProfile(): Resource<User> =
        safeApiCall { api.getMyProfile() }.let { resource ->
            when (resource) {
                is Resource.Success -> Resource.Success(resource.data!!.toUser())
                is Resource.Error -> Resource.Error(resource.error)
                is Resource.Loading -> Resource.Loading()
            }
        }

    override suspend fun updateProfile(username: String?, bio: String?): Resource<Unit> =
        safeApiCall { api.updateProfile(mapOf("username" to username, "bio" to bio)) }

    override suspend fun changePassword(currentPassword: String, newPassword: String) =
        safeApiCall { api.changePassword(buildMap {
            put("oldPassword", currentPassword)
            put("newPassword", newPassword)
            // This session stays; the server ends the ones on other devices.
            tokens?.refreshToken?.let { put("refreshToken", it) }
        }) }

    override suspend fun changeEmail(newEmail: String) =
        safeApiCall { api.changeEmail(mapOf("email" to newEmail)) }

    override suspend fun followUser(userId: String) = safeApiCall { api.followUser(userId) }

    override suspend fun unfollowUser(userId: String) = safeApiCall { api.unfollowUser(userId) }

    override suspend fun setAvatar(puzzleId: String) = safeApiCall { api.updateAvatar(puzzleId) }

    override suspend fun setAvatarDrawing(draft: CraftDraft): Resource<String> {
        val request = AvatarDrawingRequest(AvatarDrawing(draft.size, CreatePuzzleGrid(palette = draft.palette, cells = draft.cells)))
        return when (val result = safeApiCall { api.updateAvatarDrawing(request) }) {
            is Resource.Success -> result.data?.avatarPuzzleId?.let { Resource.Success(it) } ?: Resource.Error(ErrorCode.UNKNOWN)
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }
    }

    override suspend fun exportData() = safeApiCallRaw { api.exportData() }

    override suspend fun deleteAccount() = safeApiCall { api.deleteAccount() }
}
