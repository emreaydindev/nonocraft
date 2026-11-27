package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.PlaylistRepository

/** Deletes the playlist; its puzzles stay where they are. */
class DeletePlaylist(private val repository: PlaylistRepository) {
    suspend operator fun invoke(id: String): Resource<Unit> = repository.delete(id)
}
