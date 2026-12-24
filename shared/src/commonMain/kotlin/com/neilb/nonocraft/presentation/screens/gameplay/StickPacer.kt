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
 * [RELEASE] to stop. It moves in eight directions: diagonally when both axes are pushed about equally, and
 * it only switches between straight and diagonal on a clear change, so a trembling finger doesn't zigzag.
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
        // The weaker axis joins in from this share of the stronger one.
        val share = if (current != null && current.dRow != 0 && current.dCol != 0) LEAVE_DIAGONAL else ENTER_DIAGONAL
        fun step(value: Float) = if (abs(value) < reach * share) 0 else if (value > 0) 1 else -1
        return StickStep(step(y), step(x))
    }

    companion object {
        const val FIRST_REPEAT_MS = 360L
        const val REPEAT_MS = 200L
        const val MIN_GAP_MS = 140L
        private const val ENGAGE = 0.5f
        private const val RELEASE = 0.35f
        private const val ENTER_DIAGONAL = 0.55f
        private const val LEAVE_DIAGONAL = 0.35f
    }
}
