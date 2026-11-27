package com.neilb.nonocraft.presentation.playlist

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** In-memory playlists; [members] maps a playlist id to its puzzle ids, [requests] records each call. */
class FakePlaylistRepository(
    initial: List<Playlist> = emptyList(),
    /** Puzzles the detail can list, by id. */
    private val puzzles: Map<String, Puzzle> = emptyMap(),
) : PlaylistRepository {
    val requests = mutableListOf<String>()
    var failNext: ErrorCode? = null
    private val lists = initial.toMutableList()
    val members = mutableMapOf<String, MutableList<String>>()
    private var nextId = 1

    private val cache = MutableStateFlow<List<Playlist>?>(null)
    override val playlists: StateFlow<List<Playlist>?> = cache
    private val changes = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val contentChanges: SharedFlow<String> = changes

    private fun <T> answer(ok: () -> T): Resource<T> {
        val fail = failNext ?: return Resource.Success(ok())
        failNext = null
        return Resource.Error(AppError(fail))
    }

    private fun snapshot(puzzleId: String? = null) = lists.map { p ->
        val ids = members[p.id].orEmpty()
        p.copy(postCount = ids.size, containsPuzzle = puzzleId != null && puzzleId in ids)
    }

    private fun publish() { cache.value = snapshot() }

    override suspend fun refresh(): Resource<List<Playlist>> {
        requests += "GET playlists"
        return answer { snapshot().also { cache.value = it } }
    }

    override suspend fun getPlaylistsFor(puzzleId: String): Resource<List<Playlist>> {
        requests += "GET playlists?puzzleId=$puzzleId"
        return answer { publish(); snapshot(puzzleId) }
    }

    override suspend fun getPlaylist(id: String): Resource<Playlist> {
        requests += "GET playlists/$id"
        val found = snapshot().firstOrNull { it.id == id } ?: return Resource.Error(ErrorCode.NOT_FOUND)
        return answer { found }
    }

    override suspend fun getPuzzles(playlistId: String, limit: Int, offset: Int): Resource<List<Puzzle>> {
        requests += "GET playlists/$playlistId/puzzles?offset=$offset"
        return answer { members[playlistId].orEmpty().mapNotNull { puzzles[it] }.drop(offset).take(limit) }
    }

    override suspend fun create(name: String): Resource<Playlist> {
        requests += "POST playlists $name"
        return answer {
            val playlist = Playlist(id = "pl${nextId++}", name = name, description = "", postCount = 0)
            lists.add(0, playlist)
            publish()
            playlist
        }
    }

    override suspend fun rename(id: String, name: String): Resource<Playlist> {
        requests += "PUT playlists/$id $name"
        return answer {
            val i = lists.indexOfFirst { it.id == id }
            lists[i] = lists[i].copy(name = name)
            publish()
            snapshot()[i]
        }
    }

    override suspend fun delete(id: String): Resource<Unit> {
        requests += "DELETE playlists/$id"
        return answer { lists.removeAll { it.id == id }; members.remove(id); publish() }
    }

    override suspend fun addPuzzle(playlistId: String, puzzleId: String): Resource<Unit> {
        requests += "POST playlists/$playlistId/puzzles $puzzleId"
        return answer {
            val ids = members.getOrPut(playlistId) { mutableListOf() }
            if (puzzleId !in ids) ids.add(0, puzzleId)
            publish()
            changes.tryEmit(playlistId)
            Unit
        }
    }

    override suspend fun removePuzzle(playlistId: String, puzzleId: String): Resource<Unit> {
        requests += "DELETE playlists/$playlistId/puzzles/$puzzleId"
        return answer {
            members[playlistId]?.remove(puzzleId)
            publish()
            changes.tryEmit(playlistId)
            Unit
        }
    }

    override fun clear() {
        cache.value = null
    }
}
