package com.neilb.nonocraft.data.remote.service

import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.*
import com.neilb.nonocraft.data.remote.unitBody
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody

/** `/playlists`: the signed-in player's own playlists. */
class PlaylistApiService(private val client: HttpClient) {

    /** [puzzleId]: each item also says whether it holds that puzzle. */
    suspend fun getPlaylists(limit: Int, offset: Int, puzzleId: String? = null): ApiResponse<List<PlaylistDto>> =
        client.get("playlists") {
            parameter("limit", limit)
            parameter("offset", offset)
            if (puzzleId != null) parameter("puzzleId", puzzleId)
        }.body()

    suspend fun createPlaylist(request: CreatePlaylistRequest): ApiResponse<PlaylistDto> =
        client.post("playlists") { setBody(request) }.body()

    suspend fun getPlaylist(playlistId: String): ApiResponse<PlaylistDto> =
        client.get("playlists/$playlistId").body()

    suspend fun renamePlaylist(playlistId: String, request: RenamePlaylistRequest): ApiResponse<PlaylistDto> =
        client.put("playlists/$playlistId") { setBody(request) }.body()

    suspend fun deletePlaylist(playlistId: String): ApiResponse<Unit> =
        client.delete("playlists/$playlistId").unitBody()

    /** Feed-shaped puzzles (grid, creator, the caller's like/follow/solved state), last added first. */
    suspend fun getPlaylistPuzzles(playlistId: String, limit: Int, offset: Int): ApiResponse<List<PuzzleDto>> =
        client.get("playlists/$playlistId/puzzles") {
            parameter("limit", limit)
            parameter("offset", offset)
        }.body()

    suspend fun addToPlaylist(playlistId: String, request: AddPuzzleToPlaylistRequest): ApiResponse<Unit> =
        client.post("playlists/$playlistId/puzzles") { setBody(request) }.unitBody()

    suspend fun removeFromPlaylist(playlistId: String, puzzleId: String): ApiResponse<Unit> =
        client.delete("playlists/$playlistId/puzzles/$puzzleId").unitBody()
}
