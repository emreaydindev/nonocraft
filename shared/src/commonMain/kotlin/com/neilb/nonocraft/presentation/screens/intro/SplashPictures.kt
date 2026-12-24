package com.neilb.nonocraft.presentation.screens.intro

/** The loading animation: tiny 5×5 nonogram pictures that fill in square by square, one after another. */
object SplashPictures {
    const val SIZE = 5
    private const val PICTURE_MS = 900L
    private const val STEP_MS = 45L
    private const val POP_MS = 180L
    private const val FADE_FROM_MS = 740L

    /** When a picture has been complete for a moment: the only time the app may open. */
    private const val LEAVE_MS = 650L
    private const val STILL_MS = 1_250L

    /** Shorter than the time a picture stays complete, so that moment is never jumped over. */
    private const val MAX_FRAME_MS = 50L

    private val pictures = listOf(
        ".#.#." + "#####" + "#####" + ".###." + "..#..",
        ".#.#." + ".#.#." + "....." + "#...#" + ".###.",
        "..#.." + ".###." + "#####" + ".#.#." + ".###.",
    )

    /** How filled a square is (0–1), [millis] after the start. */
    fun fill(row: Int, col: Int, millis: Long): Float {
        val picture = pictures[((millis / PICTURE_MS) % pictures.size).toInt()]
        if (picture[row * SIZE + col] != '#') return 0f
        val t = millis % PICTURE_MS
        val shown = ((t - (row + col) * STEP_MS).toFloat() / POP_MS).coerceIn(0f, 1f)
        val left = 1f - ((t - FADE_FROM_MS).toFloat() / (PICTURE_MS - FADE_FROM_MS)).coerceIn(0f, 1f)
        return minOf(1f - (1f - shown) * (1f - shown), left)
    }

    /**
     * The clock after a frame that came [sinceLastFrame] later. A hitch while the app loads counts as one short
     * frame, so it pauses the drawing instead of skipping a part of it.
     */
    fun advance(millis: Long, sinceLastFrame: Long): Long = millis + sinceLastFrame.coerceIn(0, MAX_FRAME_MS)

    /** The app opens on a complete picture, after every picture was shown once, however fast the session loads. */
    fun canLeave(millis: Long): Boolean =
        millis >= (pictures.size - 1) * PICTURE_MS + LEAVE_MS && millis % PICTURE_MS in LEAVE_MS..FADE_FROM_MS

    /** The same for Reduce Motion, where nothing is drawn. */
    fun canLeaveStill(millis: Long): Boolean = millis >= STILL_MS

    /** The first picture, complete: for Reduce Motion. */
    fun still(row: Int, col: Int): Float = if (pictures[0][row * SIZE + col] == '#') 1f else 0f
}
