package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/**
 * A half-played board kept on the device: the home resume card offers it and the game restores it
 * (after leaving, backgrounding or process death). Only one draft is kept (the last game left
 * unfinished); the game writes it on every move and when it goes to the background.
 */
@Serializable
data class GameDraft(
    /** The id the game was opened with (`level-004`, `daily-today`, `random-10`, a puzzle id). */
    val gameId: String,
    val size: Int,
    /** Correctly filled cells of the puzzle's filled cells, 0–100. */
    val progressPercent: Int,
    val savedAtMillis: Long,
    val userGrid: List<List<Int>> = emptyList(),
    val timeElapsed: Long = 0,
    val mistakes: Int = 0,
    val hintsUsed: Int = 0,
    /** [GameMode.apiName]; null in drafts written before S4 (classic). */
    val mode: String? = null,
    /** The puzzle actually played: `daily-today` points at another puzzle the next day. */
    val puzzleId: String? = null,
    /** The server play session it was played in (kept open while the draft exists); null offline. */
    val sessionId: String? = null,
    /** Offline random boards only: the generated solution, since the id doesn't determine it. */
    val puzzleGrid: List<List<Int>>? = null,
    /** Cells (row * size + col) a mistake or hint marked empty, which never cost another heart. */
    val settledCells: List<Int> = emptyList(),
    /**
     * A downloaded puzzle played without the server (D§6): the client session id its result is
     * queued under. Such a draft continues offline even once the connection is back.
     */
    val offlineSessionId: String? = null,
    /** What the player thinks the picture is (levels and dailies). */
    val guess: String = "",
) {
    val gameMode: GameMode get() = GameMode.fromApi(mode)
}
