package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.PublicProfileDto
import com.neilb.nonocraft.data.remote.dto.PuzzleDto
import com.neilb.nonocraft.data.remote.dto.UserSummaryDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

/** Public profiles: work with or without a token (with one they carry the caller's follow / like state). */
class ProfileApiService(private val client: HttpClient) {

    suspend fun getProfile(userId: String): ApiResponse<PublicProfileDto> = client.get("users/$userId").body()

    /** [path] is `followers` or `following`; paged, newest first. */
    suspend fun getFollowList(userId: String, path: String, limit: Int, offset: Int): ApiResponse<List<UserSummaryDto>> =
        client.get("users/$userId/$path") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()

    /** The user's published community puzzles, newest first (the owner also gets their private ones). */
    suspend fun getPuzzles(userId: String, limit: Int, offset: Int): ApiResponse<List<PuzzleDto>> =
        client.get("puzzles/user/$userId") {
            parameter("type", "community")
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()
}
