package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.PlaylistDto
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.model.PlaylistCover

fun PlaylistDto.toPlaylist(): Playlist = Playlist(
    id = id,
    name = name,
    description = description.orEmpty(),
    postCount = postCount ?: 0,
    containsPuzzle = containsPuzzle ?: false,
    covers = covers.orEmpty().map { PlaylistCover(avatarOf(it.grid, inkColours(it.paletteHex, it.grid), backgroundColour(it.paletteHex, it.grid))) },
)
