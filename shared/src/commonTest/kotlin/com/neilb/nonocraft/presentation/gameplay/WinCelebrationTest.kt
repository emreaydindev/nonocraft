package com.neilb.nonocraft.presentation.gameplay

import com.neilb.nonocraft.presentation.screens.gameplay.GameSounds
import com.neilb.nonocraft.presentation.screens.gameplay.WinCelebration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WinCelebrationTest {
    @Test
    fun theRevealRunsFromTheTopLeftToTheBottomRight() {
        assertEquals(0f, WinCelebration.cellProgress(0, 0, 10, 0f))
        assertEquals(1f, WinCelebration.cellProgress(0, 0, 10, 0.3f))
        assertEquals(0f, WinCelebration.cellProgress(9, 9, 10, 0.69f))
        assertEquals(1f, WinCelebration.cellProgress(9, 9, 10, 1f))
        assertTrue(WinCelebration.cellProgress(2, 3, 10, 0.4f) > WinCelebration.cellProgress(5, 5, 10, 0.4f))
        assertEquals(1f, WinCelebration.cellProgress(0, 0, 1, 1f))
    }

    @Test
    fun starsLightUpOneByOneAfterTheReveal() {
        assertTrue(WinCelebration.starDelayMillis(0) > WinCelebration.REVEAL_MILLIS)
        assertEquals(WinCelebration.STAR_STEP_MILLIS, WinCelebration.starDelayMillis(2) - WinCelebration.starDelayMillis(1))
    }

    @Test
    fun confettiIsTheSameForASeedAndFallsThenFades() {
        val pieces = WinCelebration.confetti()
        assertEquals(pieces, WinCelebration.confetti())
        assertEquals(70, pieces.size)
        val piece = pieces.first()
        assertNull(piece.frame(0f))
        val mid = piece.frame(piece.delay + (1 - piece.delay) / 2)!!
        assertEquals(1f, mid.alpha)
        assertTrue(mid.y > 0f)
        assertNull(piece.frame(1f))
        assertTrue(pieces.all { it.colorArgb in WinCelebration.confettiColors })
    }

    @Test
    fun aLineIsCompleteOnceEveryFilledCellOfTheRowOrColumnIsRight() {
        val solution = listOf(listOf(1, 2, 0), listOf(1, 0, 0), listOf(0, 0, 0))
        assertFalse(GameSounds.completesLine(listOf(listOf(1, 0, 0), listOf(0, 0, 0), listOf(0, 0, 0)), solution, 0, 0))
        assertTrue(GameSounds.completesLine(listOf(listOf(1, 2, 0), listOf(0, 0, 0), listOf(0, 0, 0)), solution, 0, 1))
        assertTrue(GameSounds.completesLine(listOf(listOf(1, 0, 0), listOf(1, 0, 0), listOf(0, 0, 0)), solution, 1, 0))
        // A wrong colour doesn't finish the line.
        assertFalse(GameSounds.completesLine(listOf(listOf(1, 1, 0), listOf(0, 0, 0), listOf(0, 0, 0)), solution, 0, 1))
    }
}
