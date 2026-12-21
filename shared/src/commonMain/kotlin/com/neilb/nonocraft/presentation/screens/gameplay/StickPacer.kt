package com.neilb.nonocraft.presentation.screens.gameplay

import kotlin.math.abs
import kotlin.math.max

/** One cursor step from the stick. */
data class StickStep(val dRow: Int, val dCol: Int)

/**
 * Turns the thumb stick's position into cursor steps at a steady pace, the same on both platforms. The
 * native stick calls [update] about 60 times a second while it is held.
 *
 * The first step comes at once, then nothing for [FIRST_REPEAT_MS] (so a flick moves exactly one cell),
 * then one step every [REPEAT_MS]. The stick has to pass [ENGAGE] of its travel to start and fall under
 * [RELEASE] to stop, and it only changes axis when the other one is clearly stronger, so a trembling
 * finger near a diagonal doesn't zigzag.
 */
class StickPacer {
    private var direction: StickStep? = null
    private var nextAt = 0L
    private var lastStepAt = Long.MIN_VALUE / 2

    /** [x] and [y] are the thumb's offset as a share of its travel (-1…1, y down). */
    fun update(x: Float, y: Float, nowMillis: Long): StickStep? {
        val next = directionFor(x, y)
        if (next == null) {
            direction = null
            return null
        }
        if (next != direction) {
            // A new direction steps at once, but never right on top of the last step.
            if (nowMillis - lastStepAt < MIN_GAP_MS) return null
            direction = next
            nextAt = nowMillis + FIRST_REPEAT_MS
        } else {
            if (nowMillis < nextAt) return null
            nextAt = nowMillis + REPEAT_MS
        }
        lastStepAt = nowMillis
        return next
    }

    fun reset() {
        direction = null
    }

    private fun directionFor(x: Float, y: Float): StickStep? {
        val reach = max(abs(x), abs(y))
        val current = direction
        if (reach < (if (current == null) ENGAGE else RELEASE)) return null
        val vertical = when {
            current == null -> abs(y) > abs(x)
            current.dRow != 0 -> abs(x) <= abs(y) * AXIS_BIAS
            else -> abs(y) > abs(x) * AXIS_BIAS
        }
        return if (vertical) StickStep(if (y > 0) 1 else -1, 0) else StickStep(0, if (x > 0) 1 else -1)
    }

    companion object {
        const val FIRST_REPEAT_MS = 360L
        const val REPEAT_MS = 200L
        const val MIN_GAP_MS = 140L
        private const val ENGAGE = 0.5f
        private const val RELEASE = 0.35f
        private const val AXIS_BIAS = 1.35f
    }
}
