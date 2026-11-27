package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.repository.PlaylistRepository

/** One of the player's playlists (name and count); NOT_FOUND when it was deleted. */
class GetPlaylist(private val repository: PlaylistRepository) {
    suspend operator fun invoke(id: String): Resource<Playlist> = repository.getPlaylist(id)
}
