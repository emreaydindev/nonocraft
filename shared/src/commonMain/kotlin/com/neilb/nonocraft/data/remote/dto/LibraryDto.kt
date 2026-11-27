package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /users/me/library`: counts behind the Library tiles. */
@Serializable
data class LibraryCountsDto(
    val liked: Int = 0,
    /** Community puzzles and campaign levels (dailies are counted in [dailies]). */
    val solved: Int = 0,
    /** Published community puzzles. */
    val shared: Int = 0,
    val dailies: Int = 0,
)
