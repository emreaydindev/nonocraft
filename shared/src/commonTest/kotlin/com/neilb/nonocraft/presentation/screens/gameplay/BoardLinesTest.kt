package com.neilb.nonocraft.presentation.screens.gameplay

import com.neilb.nonocraft.domain.engine.LineSolver
import com.neilb.nonocraft.domain.model.Clue
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Boards here are one row: "#" filled, "x" crossed, "." untouched; digits are palette colours. */
class BoardLinesTest {
    private fun line(text: String) = text.map { if (it == '#') 1 else if (it == 'x') -1 else if (it == '.') 0 else it.digitToInt() }

    private fun clues(solution: List<Int>): List<Clue> = buildList {
        var start = 0
        while (start < solution.size) {
            var end = start
            while (end < solution.size && solution[end] == solution[start]) end++
            if (solution[start] > 0) add(Clue(end - start, solution[start]))
            start = end
        }
    }

    private fun done(solution: String, board: String): List<Boolean> {
        val answer = line(solution)
        val row = BoardLines.rowCluesDone(listOf(line(board)), listOf(answer), 0, clues(answer))
        val col = BoardLines.colCluesDone(line(board).map { listOf(it) }, answer.map { listOf(it) }, 0, clues(answer))
        assertEquals(row, col)
        return row
    }

    @Test
    fun aNumberThatCanOnlyBeThereIsDone() {
        assertEquals(listOf(true, false), done("###..#....", "###......."))
        assertEquals(listOf(true, false), done(".###..#...", ".###......"))
        assertEquals(listOf(false, true), done("#......###", ".......###"))
        assertEquals(listOf(true, false), done("#...#.....", "#........."))
    }

    @Test
    fun aNumberThatCouldBeAnotherOneIsNot() {
        assertEquals(listOf(false, false), done("#...#.....", "....#....."))
        assertEquals(listOf(false, false), done("...##..##.", "...##....."))
        // Crosses up to the edge settle which one it is.
        assertEquals(listOf(true, false), done("...##..##.", "xxx##....."))
    }

    @Test
    fun aHalfFilledNumberIsNotDone() {
        assertEquals(listOf(false, false), done("###..#....", "##........"))
        // Certain where it goes, but the player hasn't filled it.
        assertEquals(listOf(false, false), done("####.####.", ".###......"))
    }

    @Test
    fun allNumbersOfAFinishedLineAreDone() {
        assertEquals(listOf(true, true), done("#...#.....", "#...#....."))
    }

    @Test
    fun coloursTellNumbersApart() {
        assertEquals(listOf(false, true), done("11..22....", "....22...."))
        assertEquals(listOf(true, false, false), done("1122..11..", "11........"))
    }

    @Test
    fun wrongCrossesNeverDimTheWrongNumber() {
        // The first number crossed out by mistake: the filled one looks like it, but isn't.
        assertEquals(listOf(false, false), done("#...#.....", "xxxx#....."))
        // Impossible with these crosses.
        assertEquals(listOf(false, false), done("##..##....", "##..xxxxxx"))
    }

    /** Against every arrangement, one by one, on short random lines. */
    @Test
    fun agreesWithTryingEveryArrangement() {
        val random = Random(7)
        repeat(3_000) {
            val solution = List(random.nextInt(3, 9)) { if (random.nextInt(3) == 0) 0 else random.nextInt(1, 3) }
            val clues = clues(solution)
            if (clues.isEmpty()) return@repeat
            val known = IntArray(solution.size) { i -> if (random.nextBoolean()) solution[i] else LineSolver.UNKNOWN }
            val fits = arrangements(clues, solution.size).filter { a -> a.first.indices.all { known[it] == LineSolver.UNKNOWN || known[it] == a.first[it] } }
            val expected = clues.indices.map { j ->
                val starts = fits.map { it.second[j] }.toSet()
                starts.size == 1 && (starts.first() until starts.first() + clues[j].count).all { known[it] == clues[j].colorIndex }
            }
            assertEquals(expected, LineSolver.finishedClues(known, clues), "$solution ${known.toList()}")
        }
    }

    private fun arrangements(clues: List<Clue>, size: Int): List<Pair<List<Int>, List<Int>>> {
        val found = mutableListOf<Pair<List<Int>, List<Int>>>()
        fun place(j: Int, from: Int, cells: List<Int>, starts: List<Int>) {
            if (j == clues.size) { found += cells to starts; return }
            val first = if (j > 0 && clues[j - 1].colorIndex == clues[j].colorIndex) from + 1 else from
            for (s in first..size - clues[j].count) {
                place(j + 1, s + clues[j].count, cells.mapIndexed { i, v -> if (i in s until s + clues[j].count) clues[j].colorIndex else v }, starts + s)
            }
        }
        place(0, 0, List(size) { 0 }, emptyList())
        return found
    }
}
