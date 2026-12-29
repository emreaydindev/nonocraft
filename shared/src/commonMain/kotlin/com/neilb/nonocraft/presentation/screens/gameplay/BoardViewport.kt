package com.neilb.nonocraft.presentation.screens.gameplay

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * What the player chose to look at on a zoomable board, independent of the window: the zoom factor over
 * the fitted board and the cell (in cell units, fractional) at the centre of the visible grid. Saving this
 * instead of pixel offsets keeps the same part of the board in view across a resize, fold or rotation.
 * [scale] ≤ 0 means "the whole board"; a negative centre means "the top left corner", where the player starts reading the clues.
 */
data class BoardZoom(
    val scale: Float = 0f,
    val centerCol: Float = -1f,
    val centerRow: Float = -1f,
) {
    val isDefault: Boolean get() = scale <= 0f && centerCol < 0f && centerRow < 0f

    companion object {
        val DEFAULT = BoardZoom()
    }
}

/** A cell of the board (row and column from 0). */
data class BoardCell(val row: Int, val col: Int)

/**
 * One drag over the board, kept on a single row or column so a finger that slips sideways can't mark the
 * line next to it. It stays on its first cell until it has moved half a cell, then follows the direction it
 * moved most until it lifts. Shared by the Compose and SwiftUI boards.
 */
class StrokeLine(private val startX: Float, private val startY: Float) {
    /** Null until the direction is clear. */
    private var isRow: Boolean? = null

    /** The cell of the stroke's line next to the pointer, or null when the line has left the board there. */
    fun cellAt(viewport: BoardViewport, x: Float, y: Float): BoardCell? {
        val dx = abs(x - startX)
        val dy = abs(y - startY)
        if (isRow == null && max(dx, dy) >= viewport.cell / 2f) isRow = dx >= dy
        return when (isRow) {
            null -> viewport.cellAt(startX, startY)
            true -> viewport.cellAt(x, startY)
            false -> viewport.cellAt(startX, y)
        }
    }
}

/**
 * Pixel layout of the game board for one window size and [BoardZoom], shared by the Compose and SwiftUI
 * boards so both zoom, pan, pin the clues and hit-test the same way.
 *
 * At the fitted zoom the board and its clue strips are centred as one block. Zoomed in, the grid scrolls
 * under clue strips pinned to the left and top edges (sticky clues): the row clues move only vertically
 * with the grid, the column clues only horizontally. A strip never takes more than [STRIP_SHARE] of the
 * window, so its clue slots get thinner than a cell on long clue lines at high zoom.
 *
 * Every board opens whole; the player zooms in. All values are in the caller's pixels (Android px, iOS
 * points), [maxCellPx] is the largest useful cell (the zoom limit).
 */
class BoardViewport(
    val size: Int,
    private val maxRowClues: Int,
    private val maxColClues: Int,
    val width: Float,
    val height: Float,
    requested: BoardZoom,
    private val maxCellPx: Float,
) {
    val rowClueSlots: Int = max(maxRowClues, 1)
    val colClueSlots: Int = max(maxColClues, 1)

    val isZoomable: Boolean = isZoomable(size)

    /** Cell size with the whole board and its clues fitted into the window. */
    val baseCell: Float = if (size <= 0 || width <= 0f || height <= 0f) 0f else
        min(width / (rowClueSlots + size), height / (colClueSlots + size))

    val maxScale: Float = if (!isZoomable || baseCell <= 0f) 1f else max(1f, maxCellPx / baseCell)

    val scale: Float = if (requested.scale <= 0f) 1f else requested.scale.coerceIn(1f, maxScale)

    val cell: Float = baseCell * scale

    /** Clue slot size across each strip (along the strip it is always [cell], so clues line up with lines). */
    // Never thinner than at the fitted zoom, so an unzoomed board keeps square clue slots.
    val rowClueSlot: Float = min(cell, max(baseCell, width * STRIP_SHARE / rowClueSlots))
    val colClueSlot: Float = min(cell, max(baseCell, height * STRIP_SHARE / colClueSlots))

    val rowStripWidth: Float = rowClueSlots * rowClueSlot
    val colStripHeight: Float = colClueSlots * colClueSlot

    val gridExtent: Float = size * cell

    /** Window space left for the grid next to the strips. */
    private val gridViewWidth = max(width - rowStripWidth, 0f)
    private val gridViewHeight = max(height - colStripHeight, 0f)

    val overflowsX: Boolean = gridExtent > gridViewWidth + EPSILON
    val overflowsY: Boolean = gridExtent > gridViewHeight + EPSILON

    /** Whether part of the grid is out of view (pan, sticky clues and the minimap only matter then). */
    val isPannable: Boolean = overflowsX || overflowsY

    /** Left / top edge of the grid's visible window (where the grid starts when it isn't scrolled). */
    val gridLeft: Float = if (overflowsX) rowStripWidth else (width - rowStripWidth - gridExtent) / 2f + rowStripWidth
    val gridTop: Float = if (overflowsY) colStripHeight else (height - colStripHeight - gridExtent) / 2f + colStripHeight

    /** Visible grid size in pixels. */
    val gridVisibleWidth: Float = min(gridExtent, gridViewWidth)
    val gridVisibleHeight: Float = min(gridExtent, gridViewHeight)

    val scrollX: Float = scrollFor(requested.centerCol, overflowsX, gridVisibleWidth)
    val scrollY: Float = scrollFor(requested.centerRow, overflowsY, gridVisibleHeight)

    /** Where cell (0, 0) is drawn; may be left of / above the window when scrolled. */
    val originX: Float = gridLeft - scrollX
    val originY: Float = gridTop - scrollY

    /** Left edge of the row clue strip, top edge of the column clue strip. */
    val rowStripX: Float = gridLeft - rowStripWidth
    val colStripY: Float = gridTop - colStripHeight

    val firstVisibleCol: Int = visibleFirst(scrollX)
    val lastVisibleCol: Int = visibleLast(scrollX, gridVisibleWidth)
    val firstVisibleRow: Int = visibleFirst(scrollY)
    val lastVisibleRow: Int = visibleLast(scrollY, gridVisibleHeight)

    /** The zoom as it really applies (scale and centre clamped), to store after a gesture. */
    val zoom: BoardZoom = BoardZoom(
        scale = scale,
        centerCol = if (cell > 0f) (scrollX + gridVisibleWidth / 2f) / cell else size / 2f,
        centerRow = if (cell > 0f) (scrollY + gridVisibleHeight / 2f) / cell else size / 2f,
    )

    /** The cell under a point, or null over the clues, outside the grid or outside its visible window. */
    fun cellAt(x: Float, y: Float): BoardCell? {
        if (cell <= 0f) return null
        if (x < gridLeft || x >= gridLeft + gridVisibleWidth) return null
        if (y < gridTop || y >= gridTop + gridVisibleHeight) return null
        val col = floor((x - originX) / cell).toInt()
        val row = floor((y - originY) / cell).toInt()
        if (row !in 0 until size || col !in 0 until size) return null
        return BoardCell(row, col)
    }

    /** Zooms by [factor] keeping the board point under ([focusX], [focusY]) where it is (pinch, wheel). */
    fun zoomedBy(factor: Float, focusX: Float, focusY: Float): BoardZoom {
        if (!isZoomable || cell <= 0f) return zoom
        val newScale = (scale * factor).coerceIn(1f, maxScale)
        // Board coordinates (in cells) under the focus, clamped onto the visible grid.
        val fx = focusX.coerceIn(gridLeft, gridLeft + gridVisibleWidth)
        val fy = focusY.coerceIn(gridTop, gridTop + gridVisibleHeight)
        val focusCol = (fx - originX) / cell
        val focusRow = (fy - originY) / cell
        val next = copyWith(BoardZoom(newScale, size / 2f, size / 2f))
        // Where the focus cell would land at the new scale, then shift the centre so it lands under the finger.
        val centerCol = focusCol - (fx - next.gridLeft) / next.cell + next.gridVisibleWidth / 2f / next.cell
        val centerRow = focusRow - (fy - next.gridTop) / next.cell + next.gridVisibleHeight / 2f / next.cell
        return copyWith(BoardZoom(newScale, centerCol, centerRow)).zoom
    }

    /** Moves the content by a finger delta (content follows the finger). */
    fun pannedBy(dx: Float, dy: Float): BoardZoom {
        if (!isPannable || cell <= 0f) return zoom
        return copyWith(BoardZoom(scale, zoom.centerCol - dx / cell, zoom.centerRow - dy / cell)).zoom
    }

    /** Centres the view on a point of the board given as fractions 0…1 (minimap taps and drags). */
    fun centeredOn(colFraction: Float, rowFraction: Float): BoardZoom =
        copyWith(BoardZoom(scale, colFraction.coerceIn(0f, 1f) * size, rowFraction.coerceIn(0f, 1f) * size)).zoom

    /** Brings a cell into view if it is (partly) outside it, e.g. the keyboard cursor. */
    fun revealing(row: Int, col: Int): BoardZoom {
        if (!isPannable || cell <= 0f) return zoom
        var centerCol = zoom.centerCol
        var centerRow = zoom.centerRow
        val halfCols = gridVisibleWidth / 2f / cell
        val halfRows = gridVisibleHeight / 2f / cell
        if (col < centerCol - halfCols) centerCol = col + halfCols
        if (col + 1 > centerCol + halfCols) centerCol = col + 1 - halfCols
        if (row < centerRow - halfRows) centerRow = row + halfRows
        if (row + 1 > centerRow + halfRows) centerRow = row + 1 - halfRows
        return copyWith(BoardZoom(scale, centerCol, centerRow)).zoom
    }

    /** Visible part of the grid as fractions of the whole board: left, top, width, height (minimap frame). */
    val visibleFraction: List<Float>
        get() = if (gridExtent <= 0f) listOf(0f, 0f, 1f, 1f) else listOf(
            scrollX / gridExtent, scrollY / gridExtent,
            min(1f, gridVisibleWidth / gridExtent), min(1f, gridVisibleHeight / gridExtent),
        )

    /** The same window at another zoom; the centre is kept on the board (negative would mean "default"). */
    private fun copyWith(zoom: BoardZoom) = BoardViewport(
        size, maxRowClues, maxColClues, width, height,
        BoardZoom(zoom.scale, zoom.centerCol.coerceIn(0f, size.toFloat()), zoom.centerRow.coerceIn(0f, size.toFloat())),
        maxCellPx,
    )

    private fun scrollFor(center: Float, overflows: Boolean, visible: Float): Float {
        if (!overflows) return 0f
        val c = if (center < 0f) 0f else center
        return (c * cell - visible / 2f).coerceIn(0f, gridExtent - visible)
    }

    private fun visibleFirst(scroll: Float): Int =
        if (cell <= 0f) 0 else floor(scroll / cell + EPSILON).toInt().coerceIn(0, max(size - 1, 0))

    private fun visibleLast(scroll: Float, visible: Float): Int =
        if (cell <= 0f) size - 1 else (ceil((scroll + visible) / cell - EPSILON).toInt() - 1).coerceIn(0, max(size - 1, 0))

    companion object {
        /** Boards above this size zoom (D§4 asks for it from 16×16; 11–15 also benefit on phones). */
        const val ZOOM_FROM_SIZE = 11

        /** Largest share of the window a clue strip may take. */
        const val STRIP_SHARE = 0.35f

        /** Boards from this size get the minimap when zoomed in (D§4). */
        const val MINIMAP_FROM_SIZE = 16

        private const val EPSILON = 0.001f

        fun isZoomable(size: Int): Boolean = size >= ZOOM_FROM_SIZE

        /**
         * The cells a stroke crosses from [from] (excluded) to [to] (included), one step at a time, so a fast
         * drag whose touch samples land several cells apart still fills every cell on its way.
         */
        fun cellsAlong(from: BoardCell?, to: BoardCell): List<BoardCell> {
            if (from == null || from == to) return listOf(to)
            val dRow = to.row - from.row
            val dCol = to.col - from.col
            val steps = max(kotlin.math.abs(dRow), kotlin.math.abs(dCol))
            return (1..steps).map { step ->
                BoardCell(
                    from.row + kotlin.math.round(dRow.toFloat() * step / steps).toInt(),
                    from.col + kotlin.math.round(dCol.toFloat() * step / steps).toInt(),
                )
            }
        }
    }
}
