package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/**
 * A puzzle being designed in the crafting editor, kept on this device until it is published.
 * `cells[r][c]` is 0 for empty or a 1-based index into [palette]; `palette[0]` is the background.
 */
@Serializable
data class CraftDraft(
    val id: String,
    val title: String = "",
    val description: String = "",
    val size: Int,
    val palette: List<String>,
    val cells: List<List<Int>>,
    val updatedAt: Long,
    /** Null in drafts saved before this was tracked. */
    val origin: PuzzleOrigin? = null,
    val isAiColored: Boolean = false,
) {
    val isColored: Boolean get() = palette.size > 2
    val filledCount: Int get() = cells.sumOf { row -> row.count { it > 0 } }
}
