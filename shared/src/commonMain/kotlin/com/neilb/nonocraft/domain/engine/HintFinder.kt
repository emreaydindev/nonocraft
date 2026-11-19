package com.neilb.nonocraft.domain.engine

import com.neilb.nonocraft.domain.model.Clue

/**
 * Offline hints (random generator). Same rule as the backend `nextHint`
 * (`nonocraft_backend/src/features/sessions/hint.ts`): the line with the most new deductions wins,
 * a filled cell is preferred over a cross, wrong entries count as unknown, and when line logic
 * finds nothing the first unknown filled cell is revealed. Online games ask the server instead.
 */
object HintFinder {

    data class Hint(val row: Int, val col: Int, val value: Int)

    /**
     * [solution]: 0 empty, > 0 colour. [board]: the app's grid (0 empty, -1 crossed / marked
     * mistake, > 0 filled). Null when every filled cell is already right.
     */
    fun next(solution: List<List<Int>>, board: List<List<Int>>): Hint? {
        val rows = solution.size
        val cols = solution.firstOrNull()?.size ?: 0
        val known = Array(rows) { r ->
            IntArray(cols) { c ->
                val answer = solution[r][c]
                when (val v = board.getOrNull(r)?.getOrNull(c) ?: 0) {
                    0 -> LineSolver.UNKNOWN
                    in Int.MIN_VALUE..-1 -> if (answer == 0) 0 else LineSolver.UNKNOWN
                    else -> if (answer == v) v else LineSolver.UNKNOWN
                }
            }
        }
        val missingFill = (0 until rows).any { r -> (0 until cols).any { c -> solution[r][c] > 0 && known[r][c] == LineSolver.UNKNOWN } }
        if (!missingFill) return null

        val rowClues = solution.map { cluesOf(it) }
        val colClues = (0 until cols).map { c -> cluesOf(solution.map { it[c] }) }
        var best: List<Hint> = emptyList()
        var bestScore = 0.0

        fun consider(cells: List<Hint>) {
            if (cells.isEmpty()) return
            val score = cells.size + if (cells.any { it.value > 0 }) 0.5 else 0.0
            if (score > bestScore) { best = cells; bestScore = score }
        }

        for (r in 0 until rows) {
            val poss = LineSolver.solve(known[r], rowClues[r]) ?: continue
            consider((0 until cols).filter { c -> known[r][c] == LineSolver.UNKNOWN && poss[c].size == 1 }.map { c -> Hint(r, c, poss[c].first()) })
        }
        for (c in 0 until cols) {
            val line = IntArray(rows) { known[it][c] }
            val poss = LineSolver.solve(line, colClues[c]) ?: continue
            consider((0 until rows).filter { r -> line[r] == LineSolver.UNKNOWN && poss[r].size == 1 }.map { r -> Hint(r, c, poss[r].first()) })
        }

        if (best.isNotEmpty()) {
            val pick = best.firstOrNull { it.value > 0 } ?: best.first()
            return pick.copy(value = solution[pick.row][pick.col])
        }
        for (r in 0 until rows) for (c in 0 until cols) {
            if (known[r][c] == LineSolver.UNKNOWN && solution[r][c] > 0) return Hint(r, c, solution[r][c])
        }
        return null
    }

    /** Clue runs of one solution line (empty list for an empty line). */
    fun cluesOf(line: List<Int>): List<Clue> {
        val clues = mutableListOf<Clue>()
        var count = 0
        var color = 0
        for (v in line) {
            if (v > 0 && v == color) count++
            else {
                if (count > 0) clues += Clue(count, color)
                if (v > 0) { color = v; count = 1 } else { color = 0; count = 0 }
            }
        }
        if (count > 0) clues += Clue(count, color)
        return clues
    }
}
