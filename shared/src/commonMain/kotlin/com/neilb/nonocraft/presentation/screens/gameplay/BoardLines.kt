package com.neilb.nonocraft.presentation.screens.gameplay

import com.neilb.nonocraft.domain.engine.LineSolver
import com.neilb.nonocraft.domain.model.Clue

/** Finished rows and columns: every cell the solution fills in that line holds the right colour. */
object BoardLines {
    fun isRowDone(board: List<List<Int>>, solution: List<List<Int>>, row: Int): Boolean =
        solution[row].indices.all { c -> solution[row][c] <= 0 || board[row][c] == solution[row][c] }

    fun isColDone(board: List<List<Int>>, solution: List<List<Int>>, col: Int): Boolean =
        solution.indices.all { r -> solution[r][col] <= 0 || board[r][col] == solution[r][col] }

    /** Which of a row's [clues] are finished; they are drawn dimmed. */
    fun rowCluesDone(board: List<List<Int>>, solution: List<List<Int>>, row: Int, clues: List<Clue>): List<Boolean> =
        cluesDone(board[row], solution[row], clues)

    fun colCluesDone(board: List<List<Int>>, solution: List<List<Int>>, col: Int, clues: List<Clue>): List<Boolean> =
        cluesDone(board.map { it[col] }, solution.map { it[col] }, clues)

    /**
     * All clues of a finished line, else those the player's own marks prove finished. Crosses are only the
     * player's guesses, so a clue they place somewhere wrong stays bright.
     */
    private fun cluesDone(line: List<Int>, solution: List<Int>, clues: List<Clue>): List<Boolean> {
        if (solution.indices.all { solution[it] <= 0 || line[it] == solution[it] }) return clues.map { true }
        val none = clues.map { false }
        if (line.none { it > 0 }) return none
        val known = IntArray(line.size) { if (line[it] == 0) LineSolver.UNKNOWN else line[it].coerceAtLeast(0) }
        val proven = LineSolver.finishedClues(known, clues) ?: return none
        // Compared with the same line without its wrong crosses, where the real answer always fits.
        val honest = IntArray(line.size) { if (line[it] < 0 && solution[it] > 0) LineSolver.UNKNOWN else known[it] }
        if (honest.contentEquals(known)) return proven
        val sure = LineSolver.finishedClues(honest, clues) ?: return none
        return proven.indices.map { proven[it] && sure[it] }
    }

    /** The colours with every cell in place, in palette order; none once the whole picture is done (the win takes over). */
    fun finishedColors(board: List<List<Int>>, solution: List<List<Int>>): List<Int> {
        val open = mutableSetOf<Int>()
        val used = mutableSetOf<Int>()
        for (r in solution.indices) for (c in solution[r].indices) {
            val ink = solution[r][c]
            if (ink <= 0) continue
            used += ink
            if (board[r][c] != ink) open += ink
        }
        return if (open.isEmpty()) emptyList() else (used - open).sorted()
    }

    /**
     * The cells left in the finished lines among [rows] and [cols]: nothing goes there any more, so the
     * game crosses them by itself. Lines without any filled cell are left to the player (their clue is 0).
     */
    fun leftovers(board: List<List<Int>>, solution: List<List<Int>>, rows: Iterable<Int>, cols: Iterable<Int>): Set<Pair<Int, Int>> = buildSet {
        for (r in rows) if (solution[r].any { it > 0 } && isRowDone(board, solution, r)) {
            for (c in solution[r].indices) if (solution[r][c] <= 0) add(r to c)
        }
        for (c in cols) if (solution.any { it[c] > 0 } && isColDone(board, solution, c)) {
            for (r in solution.indices) if (solution[r][c] <= 0) add(r to c)
        }
    }
}
