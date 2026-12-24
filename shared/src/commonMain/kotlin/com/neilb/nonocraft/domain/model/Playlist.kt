package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/** One of the player's own playlists (private to them). */
@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val description: String,
    val postCount: Int,
    /** Only set when the list was loaded for one puzzle (the add-to-playlist picker). */
    val containsPuzzle: Boolean = false,
) {
    /** Cover tint (ARGB), stable per playlist. */
    val coverColor: Long get() = COVER_COLORS[(id.hashCode() and Int.MAX_VALUE) % COVER_COLORS.size]

    companion object {
        const val MAX_NAME_LENGTH = 100
        private val COVER_COLORS = longArrayOf(0xFFE24B4A, 0xFF00FFDC, 0xFFFFD700, 0xFFB64FF6, 0xFF4CAF50, 0xFFFF9800)
    }
}
