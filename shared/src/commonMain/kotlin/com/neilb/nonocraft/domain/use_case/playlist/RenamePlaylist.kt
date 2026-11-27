package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.repository.PlaylistRepository

class RenamePlaylist(private val repository: PlaylistRepository) {
    suspend operator fun invoke(id: String, name: String): Resource<Playlist> {
        val clean = name.trim()
        if (clean.isEmpty() || clean.length > Playlist.MAX_NAME_LENGTH) return Resource.Error(ErrorCode.VALIDATION)
        return repository.rename(id, clean)
    }
}
