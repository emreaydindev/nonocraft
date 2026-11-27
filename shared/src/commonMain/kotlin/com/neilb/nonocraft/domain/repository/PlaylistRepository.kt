package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.model.Puzzle
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** The signed-in player's playlists, cached so every screen shows the same list. */
interface PlaylistRepository {
    /** Last loaded list, newest first; null before the first load (or after sign-out). */
    val playlists: StateFlow<List<Playlist>?>

    /** Id of a playlist whose puzzles changed (added or removed), so an open detail reloads. */
    val contentChanges: SharedFlow<String>

    /** Loads the list into [playlists]. */
    suspend fun refresh(): Resource<List<Playlist>>
    /** The list with [Playlist.containsPuzzle] set for [puzzleId]; also refreshes [playlists]. */
    suspend fun getPlaylistsFor(puzzleId: String): Resource<List<Playlist>>
    suspend fun getPlaylist(id: String): Resource<Playlist>
    suspend fun getPuzzles(playlistId: String, limit: Int, offset: Int): Resource<List<Puzzle>>
    suspend fun create(name: String): Resource<Playlist>
    suspend fun rename(id: String, name: String): Resource<Playlist>
    suspend fun delete(id: String): Resource<Unit>
    suspend fun addPuzzle(playlistId: String, puzzleId: String): Resource<Unit>
    suspend fun removePuzzle(playlistId: String, puzzleId: String): Resource<Unit>

    /** Drops the cache (sign-out). */
    fun clear()
}
