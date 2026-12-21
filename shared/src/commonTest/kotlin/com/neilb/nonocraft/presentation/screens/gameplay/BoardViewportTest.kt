package com.neilb.nonocraft.presentation.screens.gameplay

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardViewportTest {

    private fun viewport(
        size: Int = 30,
        rowClues: Int = 10,
        colClues: Int = 10,
        width: Float = 400f,
        height: Float = 600f,
        zoom: BoardZoom = BoardZoom.DEFAULT,
        preferFit: Boolean = false,
    ) = BoardViewport(size, rowClues, colClues, width, height, zoom, minCellPx = 30f, maxCellPx = 60f, preferFit = preferFit)

    private fun near(expected: Float, actual: Float, tolerance: Float = 0.01f) =
        assertTrue(abs(expected - actual) < tolerance, "expected $expected, got $actual")

    @Test
    fun smallBoardIsFittedAndCentredLikeBefore() {
        val v = viewport(size = 5, rowClues = 3, colClues = 3, width = 400f, height = 600f)
        assertFalse(v.isZoomable)
        assertEquals(1f, v.scale)
        near(50f, v.cell) // 400 / (3 + 5)
        near(150f, v.gridLeft) // strip 150 wide, starting at 0
        near(0f, v.rowStripX)
        assertFalse(v.isPannable)
        assertEquals(BoardCell(0, 0), v.cellAt(151f, v.gridTop + 1f))
        assertNull(v.cellAt(149f, v.gridTop + 1f), "the clue strip is not a cell")
    }

    @Test
    fun bigBoardStartsZoomedToATappableCellWithStickyStrips() {
        val v = viewport()
        // Fitted: 400 / 40 = 10 px cells; the default zooms to the 30 px tappable size.
        near(10f, v.baseCell)
        near(3f, v.scale)
        near(30f, v.cell)
        assertTrue(v.isPannable)
        // Strips are capped to 35 % of the window and pinned to the edges.
        near(140f, v.rowStripWidth)
        near(14f, v.rowClueSlot)
        near(0f, v.rowStripX)
        near(v.rowStripWidth, v.gridLeft)
        // Opens at the top left corner, where the first clues are.
        assertEquals(0, v.firstVisibleCol)
        assertEquals(0, v.firstVisibleRow)
        assertTrue(v.lastVisibleCol < 29)
    }

    @Test
    fun almostTappableBoardOpensFitted() {
        // 15×15 with 3 clue slots on a 400 px window: 22.2 px cells, a 1.35× zoom would be needed for 30 px.
        assertEquals(1.35f, viewport(size = 15, rowClues = 3, colClues = 3).defaultScale, 0.01f)
        // 15×15 with 2 slots in a slightly wider window needs under 1.25×: it opens fitted.
        val v = viewport(size = 15, rowClues = 2, colClues = 2, width = 425f)
        assertEquals(1f, v.scale)
        assertFalse(v.isPannable)
    }

    @Test
    fun screenReaderStartsFitted() {
        val v = viewport(preferFit = true)
        assertEquals(1f, v.scale)
        assertFalse(v.isPannable)
        assertEquals(0, v.firstVisibleCol)
        assertEquals(29, v.lastVisibleCol)
    }

    @Test
    fun panIsClampedToTheBoardEdges() {
        val v = viewport()
        val farLeft = viewport(zoom = v.pannedBy(10_000f, 10_000f))
        near(0f, farLeft.scrollX)
        near(0f, farLeft.scrollY)
        assertEquals(0, farLeft.firstVisibleCol)
        val farRight = viewport(zoom = v.pannedBy(-10_000f, -10_000f))
        near(farRight.gridExtent - farRight.gridVisibleWidth, farRight.scrollX)
        assertEquals(29, farRight.lastVisibleCol)
        assertEquals(29, farRight.lastVisibleRow)
    }

    @Test
    fun pinchKeepsTheCellUnderTheFingers() {
        val v = viewport()
        val focusX = 300f
        val focusY = 400f
        val before = v.cellAt(focusX, focusY)!!
        val zoomed = viewport(zoom = v.zoomedBy(1.5f, focusX, focusY))
        near(45f, zoomed.cell)
        assertEquals(before, zoomed.cellAt(focusX, focusY))
        // Zooming out to the limit fits the board again.
        val out = viewport(zoom = zoomed.zoomedBy(0.01f, focusX, focusY))
        assertEquals(1f, out.scale)
        assertFalse(out.isPannable)
    }

    @Test
    fun zoomIsLimitedAndSurvivesAResize() {
        val v = viewport()
        val max = viewport(zoom = v.zoomedBy(100f, 200f, 300f))
        near(60f, max.cell)
        // Same zoom in a wider window: the same cell stays in the middle of the visible grid.
        val target = viewport(zoom = v.centeredOn(0.25f, 0.75f))
        val wide = viewport(width = 800f, height = 600f, zoom = target.zoom)
        near(target.zoom.centerCol, wide.zoom.centerCol, 0.6f)
        near(target.zoom.centerRow, wide.zoom.centerRow, 0.6f)
    }

    @Test
    fun hitTestingFollowsTheScrollAndIgnoresHiddenCells() {
        val v = viewport(zoom = viewport().pannedBy(10_000f, 10_000f)) // scrolled to the top left
        assertEquals(BoardCell(0, 0), v.cellAt(v.gridLeft + 1f, v.gridTop + 1f))
        assertEquals(BoardCell(2, 3), v.cellAt(v.gridLeft + 3.5f * v.cell, v.gridTop + 2.5f * v.cell))
        assertNull(v.cellAt(v.gridLeft - 1f, v.gridTop + 10f), "row clue strip")
        assertNull(v.cellAt(v.gridLeft + 10f, v.gridTop - 1f), "column clue strip")
        val moved = viewport(zoom = v.pannedBy(-v.cell * 4, 0f))
        assertEquals(BoardCell(0, 4), moved.cellAt(moved.gridLeft + 1f, moved.gridTop + 1f))
    }

    @Test
    fun minimapFrameAndRevealCursor() {
        val v = viewport(zoom = viewport().pannedBy(10_000f, 10_000f))
        val frame = v.visibleFraction
        near(0f, frame[0])
        near(v.gridVisibleWidth / v.gridExtent, frame[2])
        val revealed = viewport(zoom = v.revealing(29, 29))
        assertEquals(29, revealed.lastVisibleCol)
        assertEquals(29, revealed.lastVisibleRow)
        // A cell already in view doesn't move the board.
        assertEquals(v.zoom, viewport(zoom = v.revealing(1, 1)).zoom)
    }

    @Test
    fun defaultViewIsRecognised() {
        assertTrue(viewport().isAtDefault)
        assertFalse(viewport(zoom = viewport().pannedBy(-50f, 0f)).isAtDefault)
    }

    @Test
    fun fastStrokeFillsTheCellsBetweenSamples() {
        assertEquals(listOf(BoardCell(2, 2)), BoardViewport.cellsAlong(null, BoardCell(2, 2)))
        assertEquals(
            listOf(BoardCell(3, 2), BoardCell(3, 3), BoardCell(3, 4), BoardCell(3, 5)),
            BoardViewport.cellsAlong(BoardCell(3, 1), BoardCell(3, 5)),
        )
        val diagonal = BoardViewport.cellsAlong(BoardCell(0, 0), BoardCell(3, 6))
        assertEquals(6, diagonal.size)
        assertEquals(BoardCell(3, 6), diagonal.last())
        // Each step moves at most one cell in each direction.
        (listOf(BoardCell(0, 0)) + diagonal).zipWithNext().forEach { (a, b) ->
            assertTrue(abs(a.row - b.row) <= 1 && abs(a.col - b.col) <= 1)
        }
    }
}
