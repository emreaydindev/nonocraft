package com.neilb.nonocraft.domain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PuzzleEditorTest {
    private fun board(vararg rows: String) = rows.map { r -> r.map { it.digitToInt() } }

    @Test
    fun mirrorPaintsEveryImage() {
        val b = PuzzleEditor.paint(PuzzleEditor.empty(5), 0, 1, 1, MirrorMode.Both)
        assertEquals(board("01010", "00000", "00000", "00000", "01010"), b)
        val h = PuzzleEditor.paint(PuzzleEditor.empty(5), 2, 2, 1, MirrorMode.Horizontal)
        assertEquals(1, h.sumOf { r -> r.sum() }, "the centre cell is its own mirror image")
    }

    @Test
    fun fillFloodsOnlyTheConnectedRegion() {
        val start = board("11111", "10001", "10101", "10001", "11111")
        val filled = PuzzleEditor.fill(start, 1, 1, 2)
        assertEquals(board("11111", "12221", "12121", "12221", "11111"), filled)
        assertEquals(start, PuzzleEditor.fill(start, 0, 0, 1), "same colour is a no-op")
    }

    @Test
    fun resizeKeepsTheTopLeftOverlap() {
        val b = board("11111", "10001", "10101", "10001", "11111")
        val big = PuzzleEditor.resize(b, 10)
        assertEquals(10, big.size)
        assertEquals(b[2] + List(5) { 0 }, big[2])
        assertEquals(board("111", "100", "101"), PuzzleEditor.resize(b, 3))
    }

    @Test
    fun checkTellsSolvableFromAmbiguous() {
        assertEquals(EditorCheck.Status.Empty, PuzzleEditor.check(PuzzleEditor.empty(5)).status)
        assertTrue(PuzzleEditor.check(board("11111", "10001", "10101", "10001", "11111")).isSolvable)
        // A diagonal: every row and column has the clue 1, which fits any order.
        val diag = PuzzleEditor.check(board("10000", "01000", "00100", "00010", "00001"))
        assertEquals(EditorCheck.Status.Ambiguous, diag.status)
        assertEquals((0 until 25).toSet(), diag.unresolved)
    }

    @Test
    fun colourBoardsAreCheckedWithTheirColours() {
        // Two colours next to each other need no gap between them.
        val b = board("12333", "21333", "33333", "33333", "33333")
        assertTrue(PuzzleEditor.check(b).isSolvable)
    }

    @Test
    fun toMonoTurnsEveryColourIntoOne() {
        assertEquals(board("101", "010"), PuzzleEditor.toMono(board("203", "080")))
    }
}
