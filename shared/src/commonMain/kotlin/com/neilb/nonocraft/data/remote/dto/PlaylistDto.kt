package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /playlists` item, `GET /playlists/:id`, and the body of create and rename. */
@Serializable
data class PlaylistDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val postCount: Int? = null,
    val createdAt: String? = null,
    /** The puzzles added last, newest first; only in the list. */
    val covers: List<PlaylistCoverDto>? = null,
    /** Present only when the list was asked about a puzzle (`?puzzleId=`). */
    val containsPuzzle: Boolean? = null,
)

/** Empty for a level or daily the player hasn't solved. */
@Serializable
data class PlaylistCoverDto(
    @Serializable(with = GridSerializer::class) val grid: List<List<Int>> = emptyList(),
    @Serializable(with = PaletteHexSerializer::class) val paletteHex: List<String> = emptyList(),
)

@Serializable
data class CreatePlaylistRequest(
    val name: String,
    val description: String? = null
)

@Serializable
data class RenamePlaylistRequest(
    val name: String
)

@Serializable
data class AddPuzzleToPlaylistRequest(
    val puzzleId: String
)
