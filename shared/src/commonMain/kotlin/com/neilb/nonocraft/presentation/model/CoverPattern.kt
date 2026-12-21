package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.domain.model.Playlist
import kotlin.random.Random

/**
 * Mirrored pixel pattern drawn from [seed] in [colors] (ARGB); null cells stay empty. The same seed
 * always gives the same pattern, so a puzzle or playlist keeps its look.
 */
fun coverPattern(seed: String, colors: List<Long>, rows: Int, cols: Int): List<List<Long?>> {
    if (colors.isEmpty()) return List(rows) { List(cols) { null } }
    val random = Random(seed.hashCode())
    val half = (cols + 1) / 2
    return List(rows) {
        val left = List(half) { if (random.nextFloat() < FILL) colors[random.nextInt(colors.size)] else null }
        List(cols) { c -> left[if (c < half) c else cols - 1 - c] }
    }
}

/** Cover art of a playlist, in its own colour. */
fun Playlist.cover(rows: Int = 5, cols: Int = 5): List<List<Long?>> = coverPattern(id, listOf(coverColor), rows, cols)

private const val FILL = 0.5f
