package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.PlaylistRepository

/** Adds ([inPlaylist] true) or removes a puzzle; adding one that is already there succeeds. */
class SetPuzzleInPlaylist(private val repository: PlaylistRepository) {
    suspend operator fun invoke(playlistId: String, puzzleId: String, inPlaylist: Boolean): Resource<Unit> =
        if (inPlaylist) repository.addPuzzle(playlistId, puzzleId) else repository.removePuzzle(playlistId, puzzleId)
}
