package com.neilb.nonocraft.presentation.screens.gameplay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StickPacerTest {
    private val right = StickStep(0, 1)
    private val down = StickStep(1, 0)

    /** Steps while holding (x, y) from [from] to [to] ms, polled every 16 ms like the native sticks. */
    private fun StickPacer.hold(x: Float, y: Float, from: Long, to: Long): List<Pair<Long, StickStep>> =
        (from..to step 16).mapNotNull { t -> update(x, y, t)?.let { t to it } }

    @Test
    fun aFlickMovesOneCell() {
        val pacer = StickPacer()
        assertEquals(listOf(right), pacer.hold(1f, 0f, 0, 300).map { it.second })
        assertNull(pacer.update(0f, 0f, 310))
    }

    @Test
    fun holdingRepeatsAtASteadyPace() {
        val times = StickPacer().hold(1f, 0f, 0, 2_000).map { it.first }
        assertEquals(9, times.size) // at once, after 360 ms, then about every 200 ms
        times.drop(1).zipWithNext().forEach { (a, b) -> assertEquals(true, b - a in 200..224) }
    }

    @Test
    fun aTremblingFingerNeitherSpeedsUpNorZigzags() {
        val pacer = StickPacer()
        // Alternates around the border between right and diagonal on every poll.
        val steps = (0..1_000L step 16).mapNotNull { t -> pacer.update(1f, if ((t / 16) % 2 == 0L) 0.6f else 0.45f, t) }
        assertEquals(setOf(StickStep(1, 1)), steps.toSet())
        assertEquals(5, steps.size)
    }

    @Test
    fun aDiagonalPushMovesDiagonally() {
        assertEquals(setOf(StickStep(1, 1)), StickPacer().hold(0.7f, 0.68f, 0, 1_000).map { it.second }.toSet())
        assertEquals(setOf(StickStep(-1, 1)), StickPacer().hold(0.65f, -0.7f, 0, 1_000).map { it.second }.toSet())
        assertEquals(setOf(StickStep(-1, -1)), StickPacer().hold(-0.7f, -0.7f, 0, 1_000).map { it.second }.toSet())
        // A slightly slanted push still goes straight.
        assertEquals(setOf(right), StickPacer().hold(0.9f, 0.4f, 0, 1_000).map { it.second }.toSet())
    }

    @Test
    fun aClearTurnStepsAtOnce() {
        val pacer = StickPacer()
        pacer.hold(1f, 0f, 0, 200)
        assertEquals(down, pacer.update(0.2f, 0.9f, 216))
    }
}
