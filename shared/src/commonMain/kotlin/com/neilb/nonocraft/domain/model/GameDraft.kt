package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/**
 * A half-played board kept on the device so the home resume card can offer it. Only one draft is
 * kept (the last game left unfinished). Writing it on every move and restoring the board is S4.
 */
@Serializable
data class GameDraft(
    val gameId: String,
    val size: Int,
    /** Correctly filled cells of the puzzle's filled cells, 0–100. */
    val progressPercent: Int,
    val savedAtMillis: Long,
    val userGrid: List<List<Int>> = emptyList(),
    val timeElapsed: Long = 0,
    val mistakes: Int = 0,
    val hintsUsed: Int = 0,
    val mode: String? = null,
)
