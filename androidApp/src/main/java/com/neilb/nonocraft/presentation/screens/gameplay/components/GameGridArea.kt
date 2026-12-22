package com.neilb.nonocraft.presentation.screens.gameplay.components

import kotlin.math.max
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.presentation.accessibility.rememberReduceMotion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import android.content.Context
import android.view.accessibility.AccessibilityManager
import com.neilb.nonocraft.presentation.screens.gameplay.BoardCell
import com.neilb.nonocraft.presentation.screens.gameplay.BoardViewport
import com.neilb.nonocraft.presentation.screens.gameplay.BoardZoom
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import com.neilb.nonocraft.presentation.accessibility.rememberAccessibilityEnabled
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.domain.model.Clue
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.clipRect
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import kotlin.math.min

/**
 * The board with its clues, scaled to whatever space it gets: it rescales on a resize, fold/unfold or any
 * configuration change, and its zoom survives those (saved as zoom + centre cell, see [BoardZoom]; the game
 * itself lives in the shared view model). Touching, clicking or dragging over cells reports each cell once
 * through [onCellClick].
 *
 * Boards from 11×11 zoom ([BoardViewport]): they open at a tappable cell size, pinch / Ctrl or plain mouse
 * wheel zoom around the fingers or pointer, two fingers pan, and the clue strips stay pinned to the left and
 * top edges while the grid scrolls under them. One finger always paints: its first cell waits a moment, so a
 * pinch that starts with one finger never marks a cell. Boards from 16×16 get a minimap while zoomed in.
 */
@Composable
fun GameGridArea(
    puzzle: Puzzle,
    userGrid: List<List<Int>>,
    rowClues: List<List<Clue>>,
    colClues: List<List<Clue>>,
    cursorRow: Int,
    cursorCol: Int,
    onCellClick: (row: Int, col: Int) -> Unit,
    isCursorVisible: Boolean,
    modifier: Modifier = Modifier,
    /** A finger's stroke starts / ends; every cell in between is one move for the game's rules. */
    onStrokeStart: () -> Unit = {},
    onStrokeEnd: () -> Unit = {},
    /** Finished rows and columns: their clues are dimmed. */
    rowsDone: List<Boolean> = emptyList(),
    colsDone: List<Boolean> = emptyList(),
    /** First big board on this device: an animated pinch, until it is tapped away or used. */
    showsZoomHint: Boolean = false,
    onZoomHintDone: () -> Unit = {},
    /** The cell a hint just opened, ringed in gold at [hintAlpha]. */
    hintCell: Pair<Int, Int>? = null,
    hintAlpha: () -> Float = { 0f },
    cellActions: BoardCellActions? = null,
    showColorPatterns: Boolean = false,
    /** Settings › Neon effects: a soft glow around filled cells and the board. */
    neonGlow: Boolean = false,
    /** Wrong-move warning: this cell is painted red at [flashAlpha] (it fades out). */
    flashCell: Pair<Int, Int>? = null,
    flashAlpha: () -> Float = { 0f },
    /** Builds the invisible nodes screen readers use (see [rememberAccessibilityEnabled]). */
    exposesCells: Boolean = rememberAccessibilityEnabled(),
) {
    // Room for every clue number of a big board in each colour, plain and dimmed; the default keeps 8.
    val textMeasurer = rememberTextMeasurer(cacheSize = 512)
    val colors = remember(puzzle.paletteHex) { puzzle.paletteHex.map { it.toColor() } }
    // Keyed by the board size so a new puzzle starts at the default zoom, but a recreation keeps it.
    var zoom by rememberSaveable(puzzle.size, stateSaver = BoardZoomSaver) { mutableStateOf(BoardZoom.DEFAULT) }
    val currentOnCellClick by rememberUpdatedState(onCellClick)
    val currentStrokeStart by rememberUpdatedState(onStrokeStart)
    val currentStrokeEnd by rememberUpdatedState(onStrokeEnd)
    val currentShowsZoomHint by rememberUpdatedState(showsZoomHint)
    val currentZoomHintDone by rememberUpdatedState(onZoomHintDone)
    val screenReaderOn = rememberTouchExplorationEnabled()

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current
        val availableWidth = with(density) { maxWidth.toPx() }
        val availableHeight = with(density) { maxHeight.toPx() }
        val minCellPx = with(density) { MinTappableCell.toPx() }
        val maxCellPx = with(density) { MaxZoomedCell.toPx() }

        val maxRowClueCount = remember(rowClues) { rowClues.maxOfOrNull { it.size } ?: 1 }
        val maxColClueCount = remember(colClues) { colClues.maxOfOrNull { it.size } ?: 1 }
        val subGridSize = remember(puzzle.size) { getSubGridSize(puzzle.size) }

        fun viewportFor(z: BoardZoom) = BoardViewport(
            puzzle.size, maxRowClueCount, maxColClueCount, availableWidth, availableHeight, z,
            minCellPx = minCellPx, maxCellPx = maxCellPx, preferFit = screenReaderOn,
        )
        // Remembered, so the layers below are only drawn again when the view really changed.
        val viewport = remember(zoom, puzzle.size, maxRowClueCount, maxColClueCount, availableWidth, availableHeight, minCellPx, maxCellPx, screenReaderOn) {
            viewportFor(zoom)
        }
        val patterns = showColorPatterns && puzzle.paletteHex.size > 1 // shapes only tell colours apart
        val bloom = remember(userGrid, colors, neonGlow) { if (neonGlow) bloomImage(userGrid, colors) else null }

        // The keyboard / stick cursor never leaves the visible part of a zoomed board.
        LaunchedEffect(cursorRow, cursorCol, isCursorVisible) {
            if (isCursorVisible) zoom = viewportFor(zoom).revealing(cursorRow, cursorCol)
        }

        // A hint outside the visible part scrolls into view.
        LaunchedEffect(hintCell) {
            hintCell?.let { (row, col) -> zoom = viewportFor(zoom).revealing(row, col) }
        }

        // Clue numbers are drawn with the font scale ignored: they stay a fixed share of the cell and
        // grow with the board, never with the system font size (which would overflow the cells).
        val clueDensity = remember(density.density) { Density(density.density, fontScale = 1f) }
        val gestureKeys = arrayOf<Any>(puzzle.size, availableWidth, availableHeight, maxRowClueCount, maxColClueCount, screenReaderOn)

        // Three layers, each kept by the system until its own content changes: the cells (a move), the clues
        // (a finished line, a zoom) and the marks (cursor, flash and hint animations).
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .pointerInput(*gestureKeys) {
                    // A touch or click registers on press, and a drag reports each cell once as the pointer
                    // enters it. On zoomable boards two fingers pinch and pan instead.
                    awaitEachGesture {
                        // The previous stroke is over once every finger was up, whichever way it ended.
                        currentStrokeEnd()
                        var lastCell: BoardCell? = null
                        // A fast drag can skip cells between two samples: fill the ones on its way.
                        fun report(cell: BoardCell?) {
                            if (cell == null || cell == lastCell) return
                            for (step in BoardViewport.cellsAlong(lastCell, cell)) {
                                lastCell = step
                                currentOnCellClick(step.row, step.col)
                            }
                        }

                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Right and middle mouse clicks don't paint (some input sources report no
                        // button at all, so only those are rejected rather than requiring primary).
                        val buttons = currentEvent.buttons
                        if (down.type == PointerType.Mouse && (buttons.isSecondaryPressed || buttons.isTertiaryPressed)) {
                            return@awaitEachGesture
                        }
                        currentStrokeStart()
                        val zoomable = BoardViewport.isZoomable(puzzle.size)
                        // A mouse or pen can't pinch, so it paints at once; a finger on a zoomable board waits.
                        var pending: BoardCell? = viewportFor(zoom).cellAt(down.position.x, down.position.y)
                        if (!zoomable || down.type != PointerType.Touch) {
                            report(pending)
                            pending = null
                        } else {
                            // A second finger within the delay turns this into a pinch; else the cell is painted.
                            val second = withTimeoutOrNull(PaintDelayMillis) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } > 1) return@withTimeoutOrNull event
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) return@withTimeoutOrNull null
                                    if (viewportFor(zoom).cellAt(change.position.x, change.position.y) != pending) return@withTimeoutOrNull null
                                }
                                @Suppress("UNREACHABLE_CODE") null
                            }
                            if (second != null) {
                                pending = null
                                if (currentShowsZoomHint) currentZoomHintDone()
                                transform(second) { zoom = it(viewportFor(zoom)) }
                                return@awaitEachGesture
                            }
                            report(pending)
                            pending = null
                            val change = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) return@awaitEachGesture
                            report(viewportFor(zoom).cellAt(change.position.x, change.position.y))
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            // A second finger after painting started ends the stroke; it doesn't zoom.
                            if (event.changes.count { it.pressed } > 1) break
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            report(viewportFor(zoom).cellAt(change.position.x, change.position.y))
                        }
                    }
                }
                .pointerInput(*gestureKeys) {
                    // Mouse wheel / trackpad scroll zooms big boards around the pointer (Chromebooks, tablets
                    // with a mouse).
                    if (!BoardViewport.isZoomable(puzzle.size)) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type != PointerEventType.Scroll) continue
                            val change = event.changes.firstOrNull() ?: continue
                            val delta = change.scrollDelta.y
                            if (delta == 0f) continue
                            zoom = viewportFor(zoom).zoomedBy(if (delta < 0) 1.1f else 1f / 1.1f, change.position.x, change.position.y)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            val v = viewport
            val cellSize = v.cell
            val startX = v.originX
            val startY = v.originY
            val gridRect = Rect(Offset(v.gridLeft, v.gridTop), Size(v.gridVisibleWidth, v.gridVisibleHeight))
            if (neonGlow) drawNeonHalo(gridRect.left, gridRect.top, gridRect.size)
            clipRect(gridRect.left, gridRect.top, gridRect.right, gridRect.bottom) {
                drawRect(SurfaceDark, gridRect.topLeft, gridRect.size)
                if (bloom != null) drawNeonBloom(bloom, puzzle.size, cellSize, startX, startY)
                drawUserCells(userGrid, colors, cellSize, startX, startY, patterns, textMeasurer, clueDensity, v)
                drawGridLines(puzzle.size, subGridSize, cellSize, startX, startY)
            }
        }

        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            drawClues(rowClues, colClues, colors, viewport, textMeasurer, clueDensity, patterns, rowsDone, colsDone)
        }

        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val v = viewport
            val cellSize = v.cell
            fun at(row: Int, col: Int) = Offset(v.originX + col * cellSize, v.originY + row * cellSize)
            clipRect(v.gridLeft, v.gridTop, v.gridLeft + v.gridVisibleWidth, v.gridTop + v.gridVisibleHeight) {
                flashCell?.let { (row, col) ->
                    val alpha = flashAlpha()
                    if (alpha > 0f) drawRect(DangerRed.copy(alpha = alpha), at(row, col), Size(cellSize, cellSize))
                }
                hintCell?.let { (row, col) ->
                    val alpha = hintAlpha()
                    if (alpha > 0f) {
                        val stroke = max(3.dp.toPx(), cellSize * 0.12f)
                        drawRect(GameGold.copy(alpha = 0.35f * alpha), at(row, col), Size(cellSize, cellSize))
                        drawRect(
                            GameGold.copy(alpha = alpha), at(row, col) + Offset(stroke / 2, stroke / 2),
                            Size(cellSize - stroke, cellSize - stroke), style = Stroke(stroke),
                        )
                    }
                }
                drawCursor(cursorRow, cursorCol, cellSize, v.originX, v.originY, isCursorVisible)
            }
        }

        if (exposesCells) BoardSemantics(
            puzzle = puzzle,
            userGrid = userGrid,
            rowClues = rowClues,
            colClues = colClues,
            viewport = viewport,
            onCellClick = onCellClick,
            cellActions = cellActions,
        )

        if (showsZoomHint && viewport.isZoomable && !screenReaderOn) PinchHint(onDone = onZoomHintDone)

        if (viewport.isZoomable) {
            val minimapSide = (minOf(maxWidth, maxHeight) * 0.26f).coerceIn(72.dp, 120.dp)
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!viewport.isAtDefault) {
                    IconButton(
                        onClick = { zoom = BoardZoom.DEFAULT },
                        modifier = Modifier.size(48.dp).background(SurfaceDark.copy(0.85f), CircleShape)
                    ) { Icon(Icons.Rounded.ZoomOutMap, contentDescription = stringResource(R.string.game_reset_zoom), tint = NeonCyan) }
                }
                if (viewport.isPannable && puzzle.size >= BoardViewport.MINIMAP_FROM_SIZE) {
                    BoardMinimap(
                        userGrid = userGrid,
                        colors = colors,
                        visible = viewport.visibleFraction,
                        onMoveTo = { colFraction, rowFraction -> zoom = viewportFor(zoom).centeredOn(colFraction, rowFraction) },
                        modifier = Modifier.size(minimapSide),
                    )
                }
            }
        }
    }
}

/** Two fingers spreading over the board: shows that a big board zooms. A tap closes it. */
@Composable
private fun PinchHint(onDone: () -> Unit) {
    val open = if (rememberReduceMotion()) 1f else {
        val transition = rememberInfiniteTransition(label = "pinch")
        val value by transition.animateFloat(
            0f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pinch",
        )
        value
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(170.dp)) {
            val reach = 22.dp.toPx() + 34.dp.toPx() * open
            val half = 26.dp.toPx() + 32.dp.toPx() * open
            drawRoundRect(
                NeonCyan.copy(alpha = 0.7f), Offset(center.x - half, center.y - half), Size(2 * half, 2 * half),
                androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
            )
            for (sign in listOf(1f, -1f)) {
                val at = center + Offset(reach * sign, -reach * sign)
                drawCircle(Color.White.copy(alpha = 0.9f), 19.dp.toPx(), at)
                drawCircle(NeonCyan, 19.dp.toPx(), at, style = Stroke(3.dp.toPx()))
            }
        }
        Text(stringResource(R.string.game_zoom_hint_title), color = Color.White, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.game_zoom_hint_body), color = Color.White.copy(alpha = 0.8f), fontFamily = AppFont, fontSize = 15.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
        )
        Text(
            stringResource(R.string.game_zoom_hint_ok), color = Color(AppPalette.current.onPrimary), fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            modifier = Modifier.background(NeonCyan, CircleShape).padding(horizontal = 28.dp, vertical = 12.dp),
        )
    }
}

/** Pinch and two-finger pan until every finger is up, starting from the event that brought the second finger. */
private suspend fun AwaitPointerEventScope.transform(first: PointerEvent, apply: ((BoardViewport) -> BoardZoom) -> Unit) {
    var event = first
    while (true) {
        val pressed = event.changes.count { it.pressed }
        if (pressed == 0) return
        if (pressed > 1) {
            val zoomChange = event.calculateZoom()
            val pan = event.calculatePan()
            val centroid = event.calculateCentroid(useCurrent = true)
            if (centroid != Offset.Unspecified) {
                apply { it.zoomedBy(zoomChange, centroid.x, centroid.y) }
                apply { it.pannedBy(pan.x, pan.y) }
            }
            event.changes.forEach { if (it.positionChanged()) it.consume() }
        }
        event = awaitPointerEvent()
    }
}

/**
 * The whole board in miniature with the visible part framed; a tap or drag moves the view there. TalkBack
 * users get the board fitted (no zoom), so it is hidden from them.
 */
@Composable
private fun BoardMinimap(
    userGrid: List<List<Int>>,
    colors: List<Color?>,
    visible: List<Float>,
    onMoveTo: (colFraction: Float, rowFraction: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnMoveTo by rememberUpdatedState(onMoveTo)
    val description = stringResource(R.string.game_board_overview)
    Canvas(
        modifier = modifier
            .background(SurfaceDark.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
            .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
            .padding(6.dp)
            .semantics { contentDescription = description; invisibleToUser() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    currentOnMoveTo(down.position.x / size.width, down.position.y / size.height)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        currentOnMoveTo(change.position.x / size.width, change.position.y / size.height)
                    }
                }
            }
    ) {
        val n = userGrid.size.coerceAtLeast(1)
        val cell = size.minDimension / n
        drawRect(BorderDark.copy(alpha = 0.6f), Offset.Zero, Size(cell * n, cell * n))
        for (row in userGrid.indices) for (col in userGrid[row].indices) {
            val value = userGrid[row][col]
            if (value <= 0) continue
            val color = colors.getOrNull(value - 1) ?: NeonCyan
            drawRect(color, Offset(col * cell, row * cell), Size(cell, cell))
        }
        val (left, top, width, height) = visible
        drawRect(
            NeonCyan,
            Offset(left * cell * n, top * cell * n),
            Size(width * cell * n, height * cell * n),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

/** Zoom and centre cell, saved across configuration changes and process death. */
private val BoardZoomSaver = listSaver<BoardZoom, Float>(
    save = { listOf(it.scale, it.centerCol, it.centerRow) },
    restore = { BoardZoom(it[0], it[1], it[2]) }
)

/** TalkBack (touch exploration) on: the board starts fitted so every cell has a node on screen. */
@Composable
private fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

/** Smallest cell a finger hits reliably: a zoomable board opens at least this big. */
private val MinTappableCell = 22.dp

/** Zoom limit: cells never get bigger than this. */
private val MaxZoomedCell = 72.dp

/** How long a finger's first cell waits for a second finger (a pinch) before it is painted. */
private const val PaintDelayMillis = 90L

private fun DrawScope.drawClues(
    rowClues: List<List<Clue>>,
    colClues: List<List<Clue>>,
    colors: List<Color?>,
    v: BoardViewport,
    textMeasurer: TextMeasurer,
    clueDensity: Density,
    showPatterns: Boolean,
    rowsDone: List<Boolean>,
    colsDone: List<Boolean>,
) {
    val cellSize = v.cell
    // With colour patterns on, each clue number moves up and its colour's shape sits under it. A slot is a
    // cell along the line and may be thinner across the strip (sticky strips on a zoomed board).
    fun drawClue(clue: Clue, x: Float, y: Float, w: Float, h: Float, isDone: Boolean) {
        val color = (colors.getOrNull(clue.colorIndex - 1) ?: NeonCyan).copy(alpha = if (isDone) 0.35f else 1f)
        val side = min(w, h)
        val textLayoutResult = textMeasurer.measure(
            text = clue.count.toString(),
            style = TextStyle(
                color = color,
                fontSize = with(clueDensity) { (side * if (showPatterns) 0.38f else 0.45f).toSp() },
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont
            ),
            density = clueDensity
        )
        val textTop = if (showPatterns) y + (h - side) / 2f + side * 0.04f else y + (h - textLayoutResult.size.height) / 2f
        drawText(
            textLayoutResult = textLayoutResult,
            topLeft = Offset(x + (w - textLayoutResult.size.width) / 2f, textTop)
        )
        if (showPatterns) {
            val glyph = side * 0.24f
            drawPaletteGlyph(
                clue.colorIndex,
                Rect(Offset(x + (w - glyph) / 2f, y + (h - side) / 2f + side * 0.68f), Size(glyph, glyph)),
                color, textMeasurer, clueDensity
            )
        }
    }

    // Opaque once the grid scrolls under the strips, as before otherwise.
    val clueBgColor = if (v.isPannable) SurfaceDark else SurfaceDark.copy(alpha = 0.5f)
    val rowSlot = v.rowClueSlot
    val colSlot = v.colClueSlot

    clipRect(v.rowStripX, v.gridTop, v.gridLeft, v.gridTop + v.gridVisibleHeight) {
        drawRect(clueBgColor, Offset(v.rowStripX, v.gridTop), Size(v.rowStripWidth, v.gridVisibleHeight))
        for (rowIndex in v.firstVisibleRow..v.lastVisibleRow) {
            val clues = rowClues.getOrNull(rowIndex) ?: continue
            val y = v.originY + rowIndex * cellSize
            clues.forEachIndexed { clueIndex, clue ->
                if (clue.count == 0) return@forEachIndexed
                drawClue(clue, v.gridLeft - (clues.size - clueIndex) * rowSlot, y, rowSlot, cellSize, rowsDone.getOrNull(rowIndex) == true)
            }
        }
    }

    clipRect(v.gridLeft, v.colStripY, v.gridLeft + v.gridVisibleWidth, v.gridTop) {
        drawRect(clueBgColor, Offset(v.gridLeft, v.colStripY), Size(v.gridVisibleWidth, v.colStripHeight))
        for (colIndex in v.firstVisibleCol..v.lastVisibleCol) {
            val clues = colClues.getOrNull(colIndex) ?: continue
            val x = v.originX + colIndex * cellSize
            clues.forEachIndexed { clueIndex, clue ->
                if (clue.count == 0) return@forEachIndexed
                drawClue(clue, x, v.gridTop - (clues.size - clueIndex) * colSlot, cellSize, colSlot, colsDone.getOrNull(colIndex) == true)
            }
        }
    }

    // A cyan edge where the grid scrolls under a strip, so it's clear there is more board that way.
    val edge = 2.dp.toPx()
    if (v.scrollX > 0f) drawRect(NeonCyan.copy(alpha = 0.6f), Offset(v.gridLeft - edge / 2f, v.gridTop), Size(edge, v.gridVisibleHeight))
    if (v.scrollY > 0f) drawRect(NeonCyan.copy(alpha = 0.6f), Offset(v.gridLeft, v.gridTop - edge / 2f), Size(v.gridVisibleWidth, edge))
}

/** Neon effects: a cyan halo around the board. */
private fun DrawScope.drawNeonHalo(startX: Float, startY: Float, boardSize: Size) {
    val halo = 6.dp.toPx()
    for (i in 3 downTo 1) {
        val spread = halo * i / 3f
        drawRect(
            NeonCyan.copy(alpha = 0.06f * (4 - i)),
            Offset(startX - spread, startY - spread),
            Size(boardSize.width + 2 * spread, boardSize.height + 2 * spread),
        )
    }
}

/** One pixel per cell with an empty edge around; stretched over the board it gives the soft glow of [drawNeonBloom]. */
private fun bloomImage(userGrid: List<List<Int>>, colors: List<Color?>): ImageBitmap {
    val side = userGrid.size + 2
    val pixels = IntArray(side * side)
    userGrid.forEachIndexed { row, values ->
        values.forEachIndexed { col, value ->
            if (value > 0) pixels[(row + 1) * side + col + 1] = (colors.getOrNull(value - 1) ?: NeonCyan).copy(alpha = 0.45f).toArgb()
        }
    }
    return android.graphics.Bitmap.createBitmap(pixels, side, side, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Neon effects: each filled cell's colour bleeds softly into its neighbours, kept inside the board. Smooth
 * scaling of one tiny picture does the blending; blurring every cell by itself was too slow on big boards.
 */
private fun DrawScope.drawNeonBloom(image: ImageBitmap, size: Int, cellSize: Float, startX: Float, startY: Float) {
    clipRect(startX, startY, startX + size * cellSize, startY + size * cellSize) {
        val side = ((size + 2) * cellSize).roundToInt()
        drawImage(
            image,
            dstOffset = IntOffset((startX - cellSize).roundToInt(), (startY - cellSize).roundToInt()),
            dstSize = IntSize(side, side),
            filterQuality = FilterQuality.Low,
        )
    }
}

private fun DrawScope.drawUserCells(
    userGrid: List<List<Int>>,
    colors: List<Color?>,
    cellSize: Float,
    startX: Float,
    startY: Float,
    showPatterns: Boolean,
    textMeasurer: TextMeasurer,
    textDensity: Density,
    v: BoardViewport,
) {
    // Neighbours of one colour are one rectangle and all crosses one draw call: far fewer calls on big boards.
    val crosses = ArrayList<Offset>()
    val inset = cellSize * 0.25f
    for (row in v.firstVisibleRow..v.lastVisibleRow) {
        val values = userGrid.getOrNull(row) ?: continue
        val y = startY + row * cellSize
        val last = min(v.lastVisibleCol, values.lastIndex)
        var col = v.firstVisibleCol
        while (col <= last) {
            val value = values[col]
            val x = startX + col * cellSize
            if (value == -1) {
                crosses += Offset(x + inset, y + inset)
                crosses += Offset(x + cellSize - inset, y + cellSize - inset)
                crosses += Offset(x + cellSize - inset, y + inset)
                crosses += Offset(x + inset, y + cellSize - inset)
            }
            if (value <= 0) {
                col++
                continue
            }
            var end = col + 1
            while (end <= last && values[end] == value) end++
            val color = colors.getOrNull(value - 1) ?: NeonCyan
            drawRect(color, Offset(x, y), Size((end - col) * cellSize, cellSize))
            if (showPatterns) {
                val glyph = cellSize * 0.3f
                for (c in col until end) drawPaletteGlyph(
                    value,
                    Rect(Offset(startX + c * cellSize + glyph, y + glyph), Size(cellSize - 2 * glyph, cellSize - 2 * glyph)),
                    PaletteGlyph.contrastOn(color), textMeasurer, textDensity
                )
            }
            col = end
        }
    }
    if (crosses.isNotEmpty()) drawPoints(crosses, PointMode.Lines, DangerRed, strokeWidth = cellSize * 0.1f)
}

private fun DrawScope.drawGridLines(size: Int, subGridSize: Int, cellSize: Float, startX: Float, startY: Float) {
    val thinStroke = 1.dp.toPx()
    val thickStroke = 3.dp.toPx()
    val gridPixelWidth = size * cellSize
    val gridPixelHeight = size * cellSize

    for (i in 0..size) {
        val isThick = i % subGridSize == 0
        val strokeWidth = if (isThick) thickStroke else thinStroke
        val color = if (isThick) TextPrimary.copy(alpha = 0.5f) else BorderDark

        drawLine(color = color, start = Offset(startX + (i * cellSize), startY), end = Offset(startX + (i * cellSize), startY + gridPixelHeight), strokeWidth = strokeWidth)
        drawLine(color = color, start = Offset(startX, startY + (i * cellSize)), end = Offset(startX + gridPixelWidth, startY + (i * cellSize)), strokeWidth = strokeWidth)
    }
}

private fun DrawScope.drawCursor(cursorRow: Int, cursorCol: Int, cellSize: Float, startX: Float, startY: Float, isCursorVisible: Boolean) {
    if (!isCursorVisible) return
    val x = startX + (cursorCol * cellSize)
    val y = startY + (cursorRow * cellSize)

    drawRect(color = NeonCyan, topLeft = Offset(x, y), size = Size(cellSize, cellSize), style = Stroke(width = 3.dp.toPx()))
    drawRect(color = NeonCyan.copy(alpha = 0.2f), topLeft = Offset(x, y), size = Size(cellSize, cellSize))
}

private fun getSubGridSize(size: Int): Int = when (size) {
    6, 9 -> 3
    8, 12 -> 4
    else -> 5
}