package com.neilb.nonocraft.presentation.screens.gameplay

/** Finished rows and columns: every cell the solution fills in that line holds the right colour. */
object BoardLines {
    fun isRowDone(board: List<List<Int>>, solution: List<List<Int>>, row: Int): Boolean =
        solution[row].indices.all { c -> solution[row][c] <= 0 || board[row][c] == solution[row][c] }

    fun isColDone(board: List<List<Int>>, solution: List<List<Int>>, col: Int): Boolean =
        solution.indices.all { r -> solution[r][col] <= 0 || board[r][col] == solution[r][col] }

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
