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
        // Alternates just around the diagonal on every poll.
        val steps = (0..1_000L step 16).mapNotNull { t -> if ((t / 16) % 2 == 0L) pacer.update(0.72f, 0.68f, t) else pacer.update(0.68f, 0.72f, t) }
        assertEquals(setOf(right), steps.toSet())
        assertEquals(5, steps.size)
    }

    @Test
    fun aClearTurnStepsAtOnce() {
        val pacer = StickPacer()
        pacer.hold(1f, 0f, 0, 200)
        assertEquals(down, pacer.update(0.2f, 0.9f, 216))
    }
}
