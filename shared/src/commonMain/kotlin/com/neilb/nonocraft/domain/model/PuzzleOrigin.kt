package com.neilb.nonocraft.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How a drawing came to be (D§10). Null wherever it is unknown: puzzles from before this was tracked. */
@Serializable
enum class PuzzleOrigin(val apiValue: String) {
    /** Every cell drawn in the editor. "Fix with AI" keeps it: it only nudges a few cells to make the board solvable. */
    @SerialName("hand") HAND("hand"),
    @SerialName("photo") PHOTO("photo"),
    @SerialName("ai") AI("ai");

    companion object {
        fun fromApi(value: String?): PuzzleOrigin? = entries.firstOrNull { it.apiValue == value }
    }
}
