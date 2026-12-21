package com.neilb.nonocraft.presentation.screens.gameplay

/** Which sound a move makes (D§17). */
object GameSounds {
    /**
     * True when the fill at ([row], [col]) finished its row or its column: every cell of that line
     * the solution fills now holds the right colour.
     */
    fun completesLine(userGrid: List<List<Int>>, solution: List<List<Int>>, row: Int, col: Int): Boolean =
        BoardLines.isRowDone(userGrid, solution, row) || BoardLines.isColDone(userGrid, solution, col)
}
