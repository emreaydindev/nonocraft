package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.*
import com.neilb.nonocraft.data.remote.unitBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText

class UserApiService(private val client: HttpClient) {

    suspend fun getMyProfile(): ApiResponse<UserDto> =
        client.get("users/me").body()

    suspend fun updateProfile(request: Map<String, String?>): ApiResponse<Unit> =
        client.put("users/me") { setBody(request.withoutNulls()) }.unitBody()

    suspend fun updateAvatar(puzzleId: String): ApiResponse<Unit> =
        client.put("users/me/avatar") { setBody(mapOf("puzzleId" to puzzleId)) }.unitBody()

    /** A drawing that isn't a puzzle on the server: it is stored for the avatar only, never published. */
    suspend fun updateAvatarDrawing(request: AvatarDrawingRequest): ApiResponse<AvatarResponse> =
        client.put("users/me/avatar") { setBody(request) }.body()

    /** The account's data as one JSON document (not wrapped like the other answers). */
    suspend fun exportData(): String = client.get("users/me/export").bodyAsText()

    suspend fun changePassword(request: Map<String, String>): ApiResponse<Unit> =
        client.put("users/me/password") { setBody(request) }.unitBody()

    suspend fun changeEmail(request: Map<String, String>): ApiResponse<Unit> =
        client.put("users/me/email") { setBody(request) }.unitBody()

    suspend fun followUser(userId: String): ApiResponse<Unit> =
        client.post("users/$userId/follow").unitBody()

    suspend fun unfollowUser(userId: String): ApiResponse<Unit> =
        client.delete("users/$userId/follow").unitBody()

    suspend fun deleteAccount(): ApiResponse<Unit> =
        client.delete("users/me").unitBody()
}

/** Unset fields are omitted from the request, so the server leaves them unchanged. */
private fun Map<String, String?>.withoutNulls(): Map<String, String> =
    mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
