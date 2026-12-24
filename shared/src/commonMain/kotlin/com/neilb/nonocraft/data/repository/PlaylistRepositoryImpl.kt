package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.data.local.SessionCache
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.mapper.toPlaylist
import com.neilb.nonocraft.data.mapper.toPuzzle
import com.neilb.nonocraft.data.remote.dto.AddPuzzleToPlaylistRequest
import com.neilb.nonocraft.data.remote.dto.CreatePlaylistRequest
import com.neilb.nonocraft.data.remote.dto.RenamePlaylistRequest
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.PlaylistApiService
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PlaylistRepositoryImpl(
    private val api: PlaylistApiService,
    private val saved: SessionCache? = null,
) : PlaylistRepository {

    private val cache = MutableStateFlow<List<Playlist>?>(null)
    override val playlists: StateFlow<List<Playlist>?> = cache.asStateFlow()

    private val changes = MutableSharedFlow<String>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val contentChanges: SharedFlow<String> = changes.asSharedFlow()

    override suspend fun refresh(): Resource<List<Playlist>> = load(puzzleId = null)

    override suspend fun getPlaylistsFor(puzzleId: String): Resource<List<Playlist>> = load(puzzleId)

    private suspend fun load(puzzleId: String?): Resource<List<Playlist>> =
        when (val result = safeApiCall { api.getPlaylists(MAX_PLAYLISTS, 0, puzzleId) }) {
            is Resource.Success -> {
                val list = result.data.orEmpty().map { it.toPlaylist() }
                cache.value = list.map { it.copy(containsPuzzle = false) }
                saved?.playlists = cache.value
                Resource.Success(list)
            }
            is Resource.Error -> {
                // Offline launch: the last known ones.
                if (cache.value == null && result.error.code == ErrorCode.NETWORK) cache.value = saved?.playlists
                Resource.Error(result.error)
            }
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun getPlaylist(id: String): Resource<Playlist> =
        when (val result = safeApiCall { api.getPlaylist(id) }) {
            is Resource.Success -> result.data?.toPlaylist()?.let { playlist ->
                upsert(playlist)
                Resource.Success(playlist)
            } ?: Resource.Error(ErrorCode.UNKNOWN)
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun getPuzzles(playlistId: String, limit: Int, offset: Int): Resource<List<Puzzle>> =
        when (val result = safeApiCall { api.getPlaylistPuzzles(playlistId, limit, offset) }) {
            is Resource.Success -> Resource.Success(result.data.orEmpty().map { it.toPuzzle() })
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun create(name: String): Resource<Playlist> =
        when (val result = safeApiCall { api.createPlaylist(CreatePlaylistRequest(name.trim())) }) {
            is Resource.Success -> result.data?.toPlaylist()?.let { playlist ->
                cache.update { (listOf(playlist) + it.orEmpty().filterNot { p -> p.id == playlist.id }) }
                Resource.Success(playlist)
            } ?: Resource.Error(ErrorCode.UNKNOWN)
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun rename(id: String, name: String): Resource<Playlist> =
        when (val result = safeApiCall { api.renamePlaylist(id, RenamePlaylistRequest(name.trim())) }) {
            is Resource.Success -> result.data?.toPlaylist()?.let { playlist ->
                upsert(playlist)
                Resource.Success(playlist)
            } ?: Resource.Error(ErrorCode.UNKNOWN)
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun delete(id: String): Resource<Unit> {
        val result = safeApiCall { api.deletePlaylist(id) }
        if (result is Resource.Success) cache.update { it?.filterNot { p -> p.id == id } }
        return result
    }

    override suspend fun addPuzzle(playlistId: String, puzzleId: String): Resource<Unit> {
        val result = safeApiCall { api.addToPlaylist(playlistId, AddPuzzleToPlaylistRequest(puzzleId)) }
        // Already there counts as done: the picker may be stale.
        if (result is Resource.Error && result.error.code == ErrorCode.CONFLICT) return Resource.Success(Unit)
        if (result is Resource.Success) {
            adjustCount(playlistId, +1)
            changes.tryEmit(playlistId)
        }
        return result
    }

    override suspend fun removePuzzle(playlistId: String, puzzleId: String): Resource<Unit> {
        val result = safeApiCall { api.removeFromPlaylist(playlistId, puzzleId) }
        if (result is Resource.Success) {
            adjustCount(playlistId, -1)
            changes.tryEmit(playlistId)
        }
        return result
    }

    override fun clear() {
        cache.value = null
        saved?.playlists = null
    }

    private fun upsert(playlist: Playlist) {
        cache.update { list -> list?.map { if (it.id == playlist.id) playlist.copy(containsPuzzle = false, covers = it.covers) else it } }
    }

    private fun adjustCount(playlistId: String, delta: Int) {
        cache.update { list ->
            list?.map { if (it.id == playlistId) it.copy(postCount = (it.postCount + delta).coerceAtLeast(0)) else it }
        }
    }

    private companion object {
        /** One page, the server's maximum; more playlists than that is out of scope for now. */
        const val MAX_PLAYLISTS = 50
    }
}
