package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.LibraryCountsDto
import com.neilb.nonocraft.data.remote.dto.PuzzleDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

/** Library lists (feed-shaped puzzles, paged) and tile counts; all need a token. */
class LibraryApiService(private val client: HttpClient) {

    suspend fun getCounts(): ApiResponse<LibraryCountsDto> = client.get("users/me/library").body()

    /** Last liked first. */
    suspend fun getLiked(limit: Int, offset: Int): ApiResponse<List<PuzzleDto>> =
        client.get("users/me/liked") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()

    /** Community puzzles and campaign levels, last solved first. */
    suspend fun getSolved(limit: Int, offset: Int): ApiResponse<List<PuzzleDto>> =
        client.get("users/me/solved") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()

    /** A user's puzzles; the owner also gets their private ones and server drafts. */
    suspend fun getUserPuzzles(userId: String, limit: Int, offset: Int): ApiResponse<List<PuzzleDto>> =
        client.get("puzzles/user/$userId") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()
}
