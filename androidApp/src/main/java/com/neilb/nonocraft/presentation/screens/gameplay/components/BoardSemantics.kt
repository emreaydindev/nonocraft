package com.neilb.nonocraft.presentation.screens.gameplay.components

import com.neilb.nonocraft.R
import androidx.compose.ui.platform.LocalContext
import android.content.res.Resources
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.neilb.nonocraft.domain.model.Clue
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.presentation.screens.gameplay.BoardViewport
import kotlin.math.roundToInt

/** Fill, cross and clear one cell without drawing (TalkBack custom actions), built on the view model's moves. */
interface BoardCellActions {
    fun fill(row: Int, col: Int, colorIndex: Int)
    fun cross(row: Int, col: Int)
    fun clear(row: Int, col: Int)
}

/**
 * Invisible TalkBack nodes over the drawn board: one per clue line ("Row 3: 1, 1, 1") and one per cell
 * ("Row 3, column 2" with its state). A double tap uses the current tool like a touch; the custom actions
 * fill with any palette colour, cross an empty cell or clear a cross. They take no touches, so drawing on
 * the board is unchanged. TalkBack reads them top to bottom: column clues, then each row's clue and cells.
 * On a zoomed board only the lines and cells in view get nodes (TalkBack users start fitted, see
 * [BoardViewport]'s `preferFit`).
 */
@Composable
internal fun BoardSemantics(
    puzzle: Puzzle,
    userGrid: List<List<Int>>,
    rowClues: List<List<Clue>>,
    colClues: List<List<Clue>>,
    viewport: BoardViewport,
    onCellClick: (row: Int, col: Int) -> Unit,
    cellActions: BoardCellActions?,
) {
    val cellSize = viewport.cell
    if (cellSize <= 0f) return
    val startX = viewport.originX
    val startY = viewport.originY
    val density = LocalDensity.current
    val cellDp = with(density) { cellSize.toDp() }
    val rowStripDp = with(density) { viewport.rowStripWidth.toDp() }
    val colStripDp = with(density) { viewport.colStripHeight.toDp() }
    val rows = viewport.firstVisibleRow..viewport.lastVisibleRow
    val cols = viewport.firstVisibleCol..viewport.lastVisibleCol
    val palette = puzzle.paletteHex
    val speech = rememberBoardSpeech()

    fun Modifier.at(x: Float, y: Float) = offset { IntOffset(x.roundToInt(), y.roundToInt()) }

    colClues.forEachIndexed { col, clues ->
        if (col !in cols) return@forEachIndexed
        val label = speech.clue(isRow = false, index = col, clues = clues, palette = palette)
        Box(
            Modifier
                .at(startX + col * cellSize, viewport.colStripY)
                .size(cellDp, colStripDp)
                .semantics { contentDescription = label }
        )
    }

    userGrid.forEachIndexed { row, values ->
        if (row !in rows) return@forEachIndexed
        val clueLabel = speech.clue(isRow = true, index = row, clues = rowClues.getOrElse(row) { emptyList() }, palette = palette)
        Box(
            Modifier
                .at(viewport.rowStripX, startY + row * cellSize)
                .size(rowStripDp, cellDp)
                .semantics { contentDescription = clueLabel }
        )
        values.forEachIndexed { col, value ->
            if (col !in cols) return@forEachIndexed
            BoardCellNode(row, col, value, startX + col * cellSize, startY + row * cellSize, cellDp, palette, speech, onCellClick, cellActions)
        }
    }
}

/** Its own composable, so a move only updates the cells it changed. */
@Composable
private fun BoardCellNode(
    row: Int,
    col: Int,
    value: Int,
    x: Float,
    y: Float,
    side: Dp,
    palette: List<String>,
    speech: BoardSpeech,
    onCellClick: (row: Int, col: Int) -> Unit,
    cellActions: BoardCellActions?,
) {
    val res = LocalContext.current.resources
    val position = speech.cellPosition(row, col)
    val state = speech.cellState(value, palette)
    Box(
        Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(side.coerceAtLeast(1.dp))
            .semantics {
                contentDescription = position
                stateDescription = state
                // Filled cells are final; empty and crossed ones take moves.
                if (value <= 0) {
                    onClick(label = res.getString(R.string.board_mark_with_tool)) { onCellClick(row, col); true }
                    if (cellActions != null) customActions = cellActionsFor(row, col, value, palette, cellActions, speech, res)
                }
            }
    )
}

private fun cellActionsFor(
    row: Int,
    col: Int,
    value: Int,
    palette: List<String>,
    actions: BoardCellActions,
    speech: BoardSpeech,
    res: Resources,
): List<CustomAccessibilityAction> = buildList {
    val colorCount = palette.size.coerceAtLeast(1)
    for (colorIndex in 1..colorCount) {
        val label = if (colorCount > 1) res.getString(R.string.board_fill_color, speech.colorLabel(colorIndex, palette)) else res.getString(R.string.game_fill)
        add(CustomAccessibilityAction(label) { actions.fill(row, col, colorIndex); true })
    }
    if (value == 0) add(CustomAccessibilityAction(res.getString(R.string.board_cross)) { actions.cross(row, col); true })
    if (value < 0) add(CustomAccessibilityAction(res.getString(R.string.board_clear)) { actions.clear(row, col); true })
}
