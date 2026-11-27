package com.neilb.nonocraft.domain.use_case.playlist

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.repository.PlaylistRepository

/** New empty playlist; with [puzzleId] that puzzle goes in at once. Names are 1-100 characters. */
class CreatePlaylist(private val repository: PlaylistRepository) {
    suspend operator fun invoke(name: String, puzzleId: String? = null): Resource<Playlist> {
        val clean = name.trim()
        if (clean.isEmpty() || clean.length > Playlist.MAX_NAME_LENGTH) return Resource.Error(ErrorCode.VALIDATION)
        val created = repository.create(clean)
        val playlist = created.data ?: return created
        if (puzzleId == null) return created
        return when (val added = repository.addPuzzle(playlist.id, puzzleId)) {
            is Resource.Success -> Resource.Success(playlist.copy(postCount = playlist.postCount + 1, containsPuzzle = true))
            else -> Resource.Error(added.error ?: AppError(ErrorCode.UNKNOWN))
        }
    }
}
