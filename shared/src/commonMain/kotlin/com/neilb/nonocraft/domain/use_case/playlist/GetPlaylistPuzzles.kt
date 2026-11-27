package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.PlaylistRepository

/** One page of a playlist's puzzles, last added first; the server drops ones gone private or blocked. */
class GetPlaylistPuzzles(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, offset: Int): Resource<List<Puzzle>> =
        repository.getPuzzles(playlistId, PAGE_SIZE, offset)

    companion object {
        const val PAGE_SIZE = 20
    }
}
