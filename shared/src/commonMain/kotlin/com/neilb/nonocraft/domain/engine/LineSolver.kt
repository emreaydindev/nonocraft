package com.neilb.nonocraft.domain.engine

import com.neilb.nonocraft.domain.model.Clue

/**
 * DP line solver shared by hints, validation and the procedural generator.
 * Cell encoding: -1 unknown, 0 empty, >0 colour index.
 * Mirrors `nonocraft_backend/src/shared/solvability.ts` so client and server agree.
 */
object LineSolver {
    const val UNKNOWN = -1

    /** For every cell, the set of values still possible; null when the line is contradictory. */
    fun solve(line: IntArray, clues: List<Clue>): Array<MutableSet<Int>>? {
        val masks = solveMasks(line, clues) ?: return null
        return Array(line.size) { i ->
            val values = mutableSetOf<Int>()
            for (v in 0 until Long.SIZE_BITS) if (masks[i] and (1L shl v) != 0L) values += v
            values
        }
    }

    /**
     * Which clues are surely finished: every arrangement that still fits [line] puts the clue on the same
     * cells, and all of them are filled. Null when the line is contradictory.
     */
    fun finishedClues(line: IntArray, clues: List<Clue>): List<Boolean>? {
        val starts = IntArray(clues.size) { NO_START }
        solveMasks(line, clues, starts) ?: return null
        return clues.mapIndexed { j, clue ->
            starts[j] >= 0 && (starts[j] until starts[j] + clue.count).all { line[it] == clue.colorIndex }
        }
    }

    private const val NO_START = -1
    private const val MANY_STARTS = -2

    /**
     * [solve] with the values of a cell as bits (bit 0 empty, bit n colour n). Plain arrays and no boxing:
     * a 30×30 board solves hundreds of lines per check, on the player's phone.
     * [starts], when given, receives the only cell where each clue can start, or [MANY_STARTS].
     */
    private fun solveMasks(line: IntArray, clues: List<Clue>, starts: IntArray? = null): LongArray? {
        val n = line.size
        val k = clues.size
        val counts = IntArray(k) { clues[it].count }
        val colors = IntArray(k) { clues[it].colorIndex }
        val width = k + 1
        // feasible[p * width + j]: the cells from p on can hold the clues from j on.
        val feasible = BooleanArray((n + 1) * width)
        feasible[n * width + k] = true
        fun canEmpty(p: Int) = p < n && line[p] <= 0
        fun fits(p: Int, j: Int): Boolean {
            if (p + counts[j] > n) return false
            for (i in p until p + counts[j]) if (line[i] != UNKNOWN && line[i] != colors[j]) return false
            return true
        }
        /** Where clue j + 1 may start after clue j at p (a gap between equal colours), or -1. */
        fun after(p: Int, j: Int): Int {
            if (!fits(p, j)) return -1
            val next = p + counts[j]
            if (j + 1 == k || colors[j + 1] != colors[j]) return next
            return if (canEmpty(next)) next + 1 else -1
        }
        for (p in n - 1 downTo 0) for (j in k downTo 0) {
            var ok = canEmpty(p) && feasible[(p + 1) * width + j]
            if (!ok && j < k) {
                val next = after(p, j)
                ok = next >= 0 && feasible[next * width + j + 1]
            }
            feasible[p * width + j] = ok
        }
        if (!feasible[0]) return null

        val possible = LongArray(n)
        val reached = BooleanArray((n + 1) * width)
        reached[0] = true
        for (p in 0 until n) for (j in 0..k) {
            if (!reached[p * width + j]) continue
            if (canEmpty(p) && feasible[(p + 1) * width + j]) {
                possible[p] = possible[p] or 1L
                reached[(p + 1) * width + j] = true
            }
            if (j == k) continue
            val next = after(p, j)
            if (next < 0 || !feasible[next * width + j + 1]) continue
            if (starts != null) starts[j] = if (starts[j] == NO_START) p else MANY_STARTS
            val end = p + counts[j]
            for (i in p until end) possible[i] = possible[i] or (1L shl colors[j])
            if (next > end) possible[end] = possible[end] or 1L
            reached[next * width + j + 1] = true
        }
        return possible
    }

    private fun isSingle(mask: Long) = mask != 0L && mask and (mask - 1) == 0L

    data class GridResult(val consistent: Boolean, val solved: Boolean, val grid: Array<IntArray>) {
        val determinedRatio: Double
            get() {
                val total = grid.sumOf { it.size }.coerceAtLeast(1)
                return grid.sumOf { row -> row.count { it != UNKNOWN } }.toDouble() / total
            }
    }

    /** Propagates line logic over the whole grid starting from [start] (or all unknown). */
    fun solveGrid(rowClues: List<List<Clue>>, colClues: List<List<Clue>>, start: Array<IntArray>? = null): GridResult {
        val rows = rowClues.size
        val cols = colClues.size
        val g = start?.map { it.copyOf() }?.toTypedArray() ?: Array(rows) { IntArray(cols) { UNKNOWN } }
        val dirtyRows = (0 until rows).toMutableSet()
        val dirtyCols = (0 until cols).toMutableSet()
        var guard = 0
        while ((dirtyRows.isNotEmpty() || dirtyCols.isNotEmpty()) && guard++ < 10_000) {
            for (r in dirtyRows.toList()) {
                dirtyRows.remove(r)
                val poss = solveMasks(g[r], rowClues[r]) ?: return GridResult(false, false, g)
                for (c in 0 until cols) if (g[r][c] == UNKNOWN && isSingle(poss[c])) {
                    g[r][c] = poss[c].countTrailingZeroBits(); dirtyCols += c
                }
            }
            for (c in dirtyCols.toList()) {
                dirtyCols.remove(c)
                val col = IntArray(rows) { g[it][c] }
                val poss = solveMasks(col, colClues[c]) ?: return GridResult(false, false, g)
                for (r in 0 until rows) if (g[r][c] == UNKNOWN && isSingle(poss[r])) {
                    g[r][c] = poss[r].countTrailingZeroBits(); dirtyRows += r
                }
            }
        }
        val solved = g.all { row -> row.none { it == UNKNOWN } }
        return GridResult(true, solved, g)
    }

    /** True when a human can solve the puzzle with pure line logic (implies a unique answer). */
    fun isLineSolvable(solution: List<List<Int>>): Boolean {
        val p = Nonogram("check", "", solution)
        return solveGrid(p.rowClues, p.colClues).solved
    }
}
