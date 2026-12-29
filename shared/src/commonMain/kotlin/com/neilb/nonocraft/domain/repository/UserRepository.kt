package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.model.User

interface UserRepository {
    suspend fun getMyProfile(): Resource<User>
    suspend fun updateProfile(username: String?, bio: String?): Resource<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Resource<Unit>
    suspend fun changeEmail(newEmail: String): Resource<Unit>
    suspend fun followUser(userId: String): Resource<Unit>
    suspend fun unfollowUser(userId: String): Resource<Unit>
    /** The puzzle drawn as the player's avatar. */
    suspend fun setAvatar(puzzleId: String): Resource<Unit>
    /** An unpublished drawing as the avatar; nobody finds it as a puzzle. Returns the avatar's id. */
    suspend fun setAvatarDrawing(draft: CraftDraft): Resource<String>
    /** Everything stored about the account, as JSON text (GDPR/KVKK access, D§16). */
    suspend fun exportData(): Resource<String>
    suspend fun deleteAccount(): Resource<Unit>
}
