package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.PlaylistDto
import com.neilb.nonocraft.domain.model.Playlist

fun PlaylistDto.toPlaylist(): Playlist = Playlist(
    id = id,
    name = name,
    description = description.orEmpty(),
    postCount = postCount ?: 0,
    containsPuzzle = containsPuzzle ?: false,
)
