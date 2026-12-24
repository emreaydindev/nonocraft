package com.neilb.nonocraft.presentation.screens.intro

/** The loading animation: tiny 5×5 nonogram pictures that fill in square by square, one after another. */
object SplashPictures {
    const val SIZE = 5
    private const val PICTURE_MS = 1_350L
    private const val STEP_MS = 65L
    private const val POP_MS = 200L
    private const val FADE_FROM_MS = 1_120L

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

    /** The first picture, complete: for Reduce Motion. */
    fun still(row: Int, col: Int): Float = if (pictures[0][row * SIZE + col] == '#') 1f else 0f
}
