package com.neilb.nonocraft.presentation.screens.gameplay

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Timing and confetti for the win celebration, drawn natively on both platforms: the solved picture
 * appears cell by cell in a diagonal wave, then the stars light up one at a time while confetti falls.
 * With Reduce Motion / Remove animations the native screens skip straight to the end state.
 */
object WinCelebration {
    /** The picture reveal, from the first cell to the last. */
    const val REVEAL_MILLIS = 900

    /** Each cell's own fade/scale within the reveal, as a share of [REVEAL_MILLIS]. */
    private const val CELL_SPAN = 0.3f

    /** Stars light up after the reveal, one every [STAR_STEP_MILLIS]. */
    const val STAR_STEP_MILLIS = 280

    /** One fall of the confetti. */
    const val CONFETTI_MILLIS = 2600

    /** When star [index] (0-based) lights up, counted from the start of the celebration. */
    fun starDelayMillis(index: Int): Int = REVEAL_MILLIS + STAR_STEP_MILLIS * (index + 1)

    /**
     * How far cell ([row], [col]) of a [size]×[size] picture is through its reveal (0…1) at [progress]
     * (0…1) of [REVEAL_MILLIS]. The wave runs from the top-left corner to the bottom-right.
     */
    fun cellProgress(row: Int, col: Int, size: Int, progress: Float): Float {
        val start = if (size <= 1) 0f else (row + col).toFloat() / (2 * (size - 1)) * (1f - CELL_SPAN)
        return ((progress - start) / CELL_SPAN).coerceIn(0f, 1f)
    }

    /** Neon confetti colours as ARGB: cyan, magenta, gold, green, violet. */
    val confettiColors: List<Long> = listOf(0xFF00F0FF, 0xFFFF2BD6, 0xFFFFD54F, 0xFF39FF88, 0xFF9B6BFF)

    /** [count] pieces from a fixed [seed], so a win always looks the same on both platforms. */
    fun confetti(seed: Int = 22, count: Int = 70): List<ConfettiPiece> {
        val random = Random(seed)
        return List(count) {
            ConfettiPiece(
                startX = random.nextFloat(),
                delay = random.nextFloat() * 0.35f,
                fall = 1.1f + random.nextFloat() * 0.4f,
                sway = 0.02f + random.nextFloat() * 0.05f,
                swayCycles = 1f + random.nextFloat() * 2f,
                spinTurns = (random.nextFloat() - 0.5f) * 6f,
                size = 0.6f + random.nextFloat() * 0.6f,
                colorArgb = confettiColors[random.nextInt(confettiColors.size)],
            )
        }
    }
}

/** One confetti piece. Positions are shares of the screen's width and height. */
data class ConfettiPiece(
    val startX: Float,
    /** Share of the fall before this piece starts. */
    val delay: Float,
    /** How far it falls over its run, in screen heights (starts just above the top). */
    val fall: Float,
    val sway: Float,
    val swayCycles: Float,
    val spinTurns: Float,
    /** Scale of the base piece size (about 8 × 14 dp/pt). */
    val size: Float,
    val colorArgb: Long,
) {
    /** Where the piece is at [t] (0…1 of [WinCelebration.CONFETTI_MILLIS]); null before it starts or after it fades. */
    fun frame(t: Float): ConfettiFrame? {
        val local = (t - delay) / (1f - delay)
        if (local <= 0f || local >= 1f) return null
        val x = startX + sway * sin(2 * PI * swayCycles * local).toFloat()
        val y = -0.05f + fall * local
        val alpha = if (local > 0.8f) (1f - local) / 0.2f else 1f
        return ConfettiFrame(x, y, 360f * spinTurns * local, alpha)
    }
}

data class ConfettiFrame(val x: Float, val y: Float, val rotationDegrees: Float, val alpha: Float)
