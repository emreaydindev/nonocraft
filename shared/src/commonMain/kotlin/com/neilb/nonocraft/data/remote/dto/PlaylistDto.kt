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
    /** Present only when the list was asked about a puzzle (`?puzzleId=`). */
    val containsPuzzle: Boolean? = null,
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
