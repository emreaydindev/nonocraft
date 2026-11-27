package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.repository.PlaylistRepository

/**
 * Reloads the player's playlists (newest first) into the shared cache. With [forPuzzleId], each one
 * also says whether it holds that puzzle (the add-to-playlist picker).
 */
class GetPlaylists(private val repository: PlaylistRepository) {
    suspend operator fun invoke(forPuzzleId: String? = null): Resource<List<Playlist>> =
        if (forPuzzleId == null) repository.refresh() else repository.getPlaylistsFor(forPuzzleId)
}
