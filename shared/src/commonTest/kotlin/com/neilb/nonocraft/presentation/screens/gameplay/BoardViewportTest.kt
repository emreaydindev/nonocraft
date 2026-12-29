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
    ) = BoardViewport(size, rowClues, colClues, width, height, zoom, maxCellPx = 60f)

    /** 3× in at the top left corner: 30 px cells. */
    private fun zoomedIn() = viewport(zoom = BoardZoom(3f))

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
    fun bigBoardOpensWhole() {
        val v = viewport()
        near(10f, v.cell) // 400 / 40
        assertEquals(1f, v.scale)
        assertFalse(v.isPannable)
        assertEquals(29, v.lastVisibleCol)
        assertEquals(29, v.lastVisibleRow)
    }

    @Test
    fun zoomedInTheStripsStick() {
        val v = zoomedIn()
        near(30f, v.cell)
        assertTrue(v.isPannable)
        // Strips are capped to 35 % of the window and pinned to the edges.
        near(140f, v.rowStripWidth)
        near(14f, v.rowClueSlot)
        near(0f, v.rowStripX)
        near(v.rowStripWidth, v.gridLeft)
        assertEquals(0, v.firstVisibleCol)
        assertEquals(0, v.firstVisibleRow)
        assertTrue(v.lastVisibleCol < 29)
    }

    @Test
    fun panIsClampedToTheBoardEdges() {
        val v = zoomedIn()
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
        val v = zoomedIn()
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
        val v = zoomedIn()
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
        val v = viewport(zoom = zoomedIn().pannedBy(10_000f, 10_000f)) // scrolled to the top left
        assertEquals(BoardCell(0, 0), v.cellAt(v.gridLeft + 1f, v.gridTop + 1f))
        assertEquals(BoardCell(2, 3), v.cellAt(v.gridLeft + 3.5f * v.cell, v.gridTop + 2.5f * v.cell))
        assertNull(v.cellAt(v.gridLeft - 1f, v.gridTop + 10f), "row clue strip")
        assertNull(v.cellAt(v.gridLeft + 10f, v.gridTop - 1f), "column clue strip")
        val moved = viewport(zoom = v.pannedBy(-v.cell * 4, 0f))
        assertEquals(BoardCell(0, 4), moved.cellAt(moved.gridLeft + 1f, moved.gridTop + 1f))
    }

    @Test
    fun minimapFrameAndRevealCursor() {
        val v = viewport(zoom = zoomedIn().pannedBy(10_000f, 10_000f))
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

    @Test
    fun aDragStaysOnTheRowOrColumnItStartedAlong() {
        val v = BoardViewport(size = 10, maxRowClues = 2, maxColClues = 2, width = 1200f, height = 1200f, requested = BoardZoom.DEFAULT, maxCellPx = 200f)
        fun x(col: Float) = v.originX + col * v.cell
        fun y(row: Float) = v.originY + row * v.cell
        // Starts near the top edge of row 4 and slips over it at once: nothing until the direction is clear.
        val row = StrokeLine(x(2.5f), y(4.05f))
        assertEquals(BoardCell(4, 2), row.cellAt(v, x(2.6f), y(3.9f)))
        assertEquals(BoardCell(4, 3), row.cellAt(v, x(3.2f), y(3.8f)))
        assertEquals(BoardCell(4, 6), row.cellAt(v, x(6.5f), y(7.5f)), "turning down later changes nothing")
        assertEquals(BoardCell(4, 1), row.cellAt(v, x(1.5f), y(4.5f)), "going back is fine")
        val column = StrokeLine(x(2.9f), y(4.5f))
        assertEquals(BoardCell(6, 2), column.cellAt(v, x(3.3f), y(6.5f)))
        assertEquals(BoardCell(8, 2), column.cellAt(v, x(9.5f), y(8.5f)))
    }
}
