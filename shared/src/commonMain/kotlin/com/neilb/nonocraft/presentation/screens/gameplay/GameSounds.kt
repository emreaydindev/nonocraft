package com.neilb.nonocraft.presentation.screens.gameplay

/** Which sound a move makes (D§17). */
object GameSounds {
    /**
     * True when the fill at ([row], [col]) finished its row or its column: every cell of that line
     * the solution fills now holds the right colour.
     */
    fun completesLine(userGrid: List<List<Int>>, solution: List<List<Int>>, row: Int, col: Int): Boolean {
        val rowDone = solution[row].indices.all { c -> solution[row][c] <= 0 || userGrid[row][c] == solution[row][c] }
        val colDone = solution.indices.all { r -> solution[r][col] <= 0 || userGrid[r][col] == solution[r][col] }
        return rowDone || colDone
    }
}
