package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.PuzzleDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

class FeedApiService(private val client: HttpClient) {

    /** `GET /feed/<tab>?range=&made=hand&limit=&offset=`: community puzzles with creator and the caller's like/follow/solved state. */
    suspend fun getFeed(path: String, range: String, limit: Int, offset: Int, handDrawnOnly: Boolean = false): ApiResponse<List<PuzzleDto>> =
        client.get("feed/$path") {
            parameter("range", range)
            if (handDrawnOnly) parameter("made", "hand")
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()
}
