package com.neilb.nonocraft.presentation.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import com.neilb.nonocraft.domain.model.EconomyRules
import com.neilb.nonocraft.domain.model.GameMode

/**
 * Starts a puzzle from a post: the root shows the mode sheet (Classic / Hardcore, plus Colored for
 * puzzles with ≥ 2 colours, D§2) and then opens the game in that mode.
 */
class GameLauncher(
    private val onChoose: (gameId: String, colourCount: Int) -> Unit,
    private val onStart: (gameId: String, mode: GameMode) -> Unit,
    private val onResume: (gameId: String, mode: GameMode) -> Unit = onStart,
) {
    /** Continues the device's draft of [gameId] in the mode it was played in (resume card). */
    fun resume(gameId: String, mode: GameMode) = onResume(gameId, mode)

    /** Opens the game directly in [mode] (e.g. the random dialog already asked for it). */
    fun start(gameId: String, mode: GameMode) = onStart(gameId, mode)

    fun choose(gameId: String, pattern: List<List<Int>>?) {
        onChoose(gameId, pattern?.let(EconomyRules::colourCount) ?: 1)
    }
}

val LocalGameLauncher = staticCompositionLocalOf { GameLauncher({ _, _ -> }, { _, _ -> }) }
