package com.neilb.nonocraft.presentation.screens.intro

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.accessibility.rememberReduceMotion
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import kotlin.math.floor
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedback
import com.neilb.nonocraft.presentation.theme.LocalAppPreferences
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.neilb.nonocraft.presentation.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val STEPS = 5
private const val COLOUR_PAGE = 3
private const val LAST_PAGE = STEPS - 1
/** The colour step: this many purple squares, then gold ones. */
private const val PURPLE_COUNT = 3
/** A square and the gap after it. */
private val CELL = 50.dp
private val PITCH = 54.dp
/** Strokes that start or stray this far outside the squares still count. */
private val REACH = 28.dp

private enum class Tool { FILL, CROSS, PURPLE, GOLD }
private enum class CellState { EMPTY, CYAN, PURPLE, GOLD, CROSS }

@Composable
fun TutorialScreen(onNavigateToDashboard: () -> Unit) {
    val pagerState = rememberPagerState { STEPS }
    val scope = rememberCoroutineScope()
    val systemHaptic = LocalHapticFeedback.current
    // Settings › Vibration switches these off too.
    val vibration = LocalAppPreferences.current.vibration
    val haptic = remember(systemHaptic, vibration) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                if (vibration) systemHaptic.performHapticFeedback(hapticFeedbackType)
            }
        }
    }

    var selectedTool by remember { mutableStateOf(Tool.FILL) }

    // Grids for each step
    val grid1 = remember { mutableStateListOf(CellState.EMPTY, CellState.EMPTY, CellState.EMPTY, CellState.EMPTY) }
    val grid2 = remember { mutableStateListOf(CellState.CYAN, CellState.EMPTY, CellState.CYAN, CellState.CYAN, CellState.CYAN) }
    // 3×3 plus sign: the middle row is done, the column clue asks for the squares above and below.
    val gridColumns = remember { mutableStateListOf(*Array(9) { if (it in 3..5) CellState.CYAN else CellState.EMPTY }) }
    val grid3 = remember { mutableStateListOf(CellState.EMPTY, CellState.EMPTY, CellState.EMPTY, CellState.EMPTY, CellState.EMPTY) }

    /** How far the hand has slid, in squares. */
    val handTravel = remember { Animatable(0f) }
    val page = pagerState.currentPage
    /** The purple squares are done and gold isn't picked yet (or the other way round): the hand points at the button. */
    val isPurpleDone = grid3.take(PURPLE_COUNT).none { it == CellState.EMPTY }
    val isGoldDone = grid3.drop(PURPLE_COUNT).none { it == CellState.EMPTY }
    val needsGold = isPurpleDone && !isGoldDone && selectedTool != Tool.GOLD
    val needsPurple = isGoldDone && !isPurpleDone && selectedTool != Tool.PURPLE
    val reduceMotion = rememberReduceMotion()
    val isSliding = page == 0 || page == COLOUR_PAGE

    LaunchedEffect(isSliding, reduceMotion) {
        handTravel.snapTo(0f)
        // Reduce Motion: the hand rests at the start of the stroke instead of sweeping over and over.
        while (isSliding && !reduceMotion) {
            handTravel.animateTo(1f, tween(900, easing = LinearOutSlowInEasing))
            delay(350.milliseconds)
            handTravel.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .safeContentPadding()
            .navigationBarsPadding()
    ) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepDots(current = page)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceDark)
                        .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                        .rippleClickable { onNavigateToDashboard() }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .visible(page != LAST_PAGE)
                ) {
                    Text(
                        text = stringResource(R.string.common_skip),
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = AppFont
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 130.dp),
                userScrollEnabled = false
            ) { p ->
                // Wraps its text, so the pager grows with the font scale and the board keeps the rest.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val titles = listOf(
                        stringResource(R.string.tutorial_1_title), stringResource(R.string.tutorial_2_title),
                        stringResource(R.string.tutorial_columns_title), stringResource(R.string.tutorial_3_title), stringResource(R.string.tutorial_4_title),
                    )
                    val descriptions = listOf(
                        stringResource(R.string.tutorial_1_body),
                        stringResource(R.string.tutorial_2_body),
                        stringResource(R.string.tutorial_columns_body),
                        stringResource(R.string.tutorial_3_body),
                        stringResource(R.string.tutorial_4_body)
                    )
                    Text(
                        text = stringResource(R.string.tutorial_step, p + 1, STEPS),
                        color = NeonCyan.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        fontFamily = AppFont
                    )
                    Text(
                        text = titles[p],
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFont,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = descriptions[p],
                        color = TextSecondary,
                        fontSize = 15.sp,
                        fontFamily = AppFont,
                        textAlign = TextAlign.Center,
                        lineHeight = 21.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (page) {
                        0 -> Step1Content(grid1, { handTravel.value }) { idx ->
                            if (grid1[idx] == CellState.EMPTY) {
                                grid1[idx] = CellState.CYAN
                                if (grid1.none { it == CellState.EMPTY }) {
                                    scope.launch { delay(600.milliseconds); pagerState.animateScrollToPage(1) }
                                }
                            }
                            true
                        }
                        1 -> Step2Content(grid2, showsHand = selectedTool == Tool.CROSS && grid2[1] == CellState.EMPTY) { idx ->
                            if (grid2[idx] == CellState.EMPTY) {
                                if (selectedTool != Tool.CROSS) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else {
                                    grid2[idx] = CellState.CROSS
                                    scope.launch { delay(800.milliseconds); selectedTool = Tool.FILL; pagerState.animateScrollToPage(2) }
                                }
                            }
                        }
                        2 -> ColumnsContent(gridColumns) { idx ->
                            if (gridColumns[idx] == CellState.EMPTY) {
                                if (idx == 1 || idx == 7) {
                                    gridColumns[idx] = CellState.CYAN
                                    if (gridColumns[1] == CellState.CYAN && gridColumns[7] == CellState.CYAN) {
                                        scope.launch { delay(600.milliseconds); selectedTool = Tool.PURPLE; pagerState.animateScrollToPage(COLOUR_PAGE) }
                                    }
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        }
                        COLOUR_PAGE -> Step3Content(
                            grid3, { handTravel.value }, handCell = grid3.indexOfFirst { it == CellState.EMPTY }.takeIf { !needsGold && !needsPurple } ?: -1,
                            onWrong = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                        ) { idx ->
                            val right = selectedTool == if (idx < PURPLE_COUNT) Tool.PURPLE else Tool.GOLD
                            if (right && grid3[idx] == CellState.EMPTY) {
                                grid3[idx] = if (selectedTool == Tool.PURPLE) CellState.PURPLE else CellState.GOLD
                                if (grid3.none { it == CellState.EMPTY }) {
                                    scope.launch { delay(600.milliseconds); pagerState.animateScrollToPage(LAST_PAGE) }
                                }
                            }
                            right || grid3[idx] != CellState.EMPTY
                        }
                        LAST_PAGE -> GoodToKnow()
                    }
                }
            }

            if (page == LAST_PAGE) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 24.dp)
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NeonCyan)
                        .rippleClickable(onClick = {
                            onNavigateToDashboard()
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.common_start),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OnNeon,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 50.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Only the steps with a choice show tools; the others just fill.
                    if (page == 1) {
                        ToolButton(Tool.CROSS, selectedTool == Tool.CROSS, Color.Transparent, showsHand = selectedTool != Tool.CROSS) { selectedTool = Tool.CROSS }
                        Spacer(Modifier.width(16.dp))
                        ToolButton(Tool.FILL, selectedTool == Tool.FILL, NeonCyan) { selectedTool = Tool.FILL }
                    } else if (page == COLOUR_PAGE) {
                        ToolButton(Tool.PURPLE, selectedTool == Tool.PURPLE, PurpleAccent, showsHand = needsPurple) { selectedTool = Tool.PURPLE }
                        Spacer(Modifier.width(16.dp))
                        ToolButton(Tool.GOLD, selectedTool == Tool.GOLD, GameGold, showsHand = needsGold) { selectedTool = Tool.GOLD }
                    }
                }
            }
        }
    }
}

@Composable
private fun Step1Content(grid: List<CellState>, handTravel: () -> Float, onFill: (Int) -> Boolean) {
    val clueLabel = stringResource(R.string.tutorial_row_clue, "4")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("4", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier
            .clearAndSetSemantics { contentDescription = clueLabel })
        SlideRow(grid, handCell = grid.indexOfFirst { it == CellState.EMPTY }, handTravel, onSlideOver = onFill)
    }
}

@Composable
private fun Step2Content(grid: List<CellState>, showsHand: Boolean, onCross: (Int) -> Unit) {
    val clueLabel = stringResource(R.string.tutorial_row_clue, "1, 3")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier
            .clearAndSetSemantics { contentDescription = clueLabel }) {
            Text("1", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("3", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        TapBoard(columns = grid.size, rows = 1, onTap = onCross) {
            if (showsHand) PointingHand(Modifier.offset(x = 74.dp, y = 22.dp).zIndex(2f))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                grid.forEachIndexed { i, state ->
                    CellView(state, i, onClick = if (state == CellState.EMPTY) ({ onCross(i) }) else null)
                }
            }
        }
    }
}

@Composable
private fun Step3Content(grid: List<CellState>, handTravel: () -> Float, handCell: Int, onWrong: () -> Unit, onFill: (Int) -> Boolean) {
    val clueLabel = stringResource(
        R.string.tutorial_row_clue,
        stringResource(R.string.board_clue_part, 3, stringResource(R.string.color_purple)) + ", " +
            stringResource(R.string.board_clue_part, 2, stringResource(R.string.color_gold))
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier
            .clearAndSetSemantics { contentDescription = clueLabel }) {
            Text("3", color = PurpleAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("2", color = GameGold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        SlideRow(grid, handCell, handTravel, onWrong, onFill)
    }
}

/**
 * Squares that only a sliding finger fills: each one the finger passes over, in any direction and at any
 * speed. A tap says to slide instead (screen readers fill square by square). [onSlideOver] answers false for
 * a square the tool in hand can't fill; [onWrong] then plays once per stroke.
 */
@Composable
private fun SlideRow(grid: List<CellState>, handCell: Int, handTravel: () -> Float, onWrong: () -> Unit = {}, onSlideOver: (Int) -> Boolean) {
    val currentSlide by rememberUpdatedState(onSlideOver)
    val currentWrong by rememberUpdatedState(onWrong)
    var isHintShown by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .strokes(
                    key = grid.size,
                    onTap = { isHintShown = true },
                    onSlide = { from, to ->
                        isHintShown = false
                        val pitch = PITCH.toPx()
                        val inset = REACH.toPx()
                        val first = floor((minOf(from.x, to.x) - inset) / pitch).toInt().coerceAtLeast(0)
                        val last = floor((maxOf(from.x, to.x) - inset) / pitch).toInt().coerceAtMost(grid.lastIndex)
                        var isRight = true
                        for (i in first..last) if (!currentSlide(i)) isRight = false
                        isRight
                    },
                    onWrong = { currentWrong() },
                )
                .padding(REACH),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(PITCH - CELL)) {
                grid.forEachIndexed { i, state -> CellView(state, i, onClick = if (state == CellState.EMPTY) ({ onSlideOver(i) }) else null) }
            }
            if (handCell >= 0) PointingHand(Modifier.offset { IntOffset(((handCell + handTravel()) * PITCH.toPx()).roundToInt() + 12.dp.roundToPx(), 20.dp.roundToPx()) })
        }
        GestureHint(R.string.tutorial_slide_hint, isHintShown, Modifier.align(Alignment.BottomCenter))
    }
}

/** A board of [columns] × [rows] squares that takes taps only; a slide says to tap instead. */
@Composable
private fun TapBoard(columns: Int, rows: Int, onTap: (Int) -> Unit, content: @Composable BoxScope.() -> Unit) {
    val currentTap by rememberUpdatedState(onTap)
    var isHintShown by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .strokes(
                    key = columns to rows,
                    onTap = { at ->
                        isHintShown = false
                        val col = floor((at.x - REACH.toPx()) / PITCH.toPx()).toInt()
                        val row = floor((at.y - REACH.toPx()) / PITCH.toPx()).toInt()
                        if (col in 0 until columns && row in 0 until rows) currentTap(row * columns + col)
                    },
                    onSlide = { _, _ -> isHintShown = true; true },
                )
                .padding(REACH),
            content = content,
        )
        GestureHint(R.string.tutorial_tap_hint, isHintShown, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun GestureHint(text: Int, isShown: Boolean, modifier: Modifier) {
    if (isShown) Text(stringResource(text), color = NeonCyan, fontSize = 13.sp, fontFamily = AppFont, softWrap = false, modifier = modifier.wrapContentWidth(unbounded = true))
}

/**
 * Tells a tap from a slide, once per touch: [onTap] when the finger lifts where it went down, [onSlide] for
 * every stretch it moves. [onSlide] answers false when the stretch was wrong; [onWrong] follows once per touch.
 */
private fun Modifier.strokes(
    key: Any,
    onTap: PointerInputScope.(Offset) -> Unit,
    onSlide: PointerInputScope.(Offset, Offset) -> Boolean,
    onWrong: () -> Unit = {},
): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        var last = down.position
        var isSlide = false
        var isWrong = false
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!isSlide && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) isSlide = true
            if (isSlide && change.position != last) {
                if (!this@pointerInput.onSlide(last, change.position) && !isWrong) { isWrong = true; onWrong() }
                last = change.position
            }
            change.consume()
            if (!change.pressed) {
                if (!isSlide) this@pointerInput.onTap(down.position)
                break
            }
        }
    }
}

/** Drawn, not an emoji: white with a dark edge so it reads on every colour and theme. */
@Composable
internal fun PointingHand(modifier: Modifier = Modifier) {
    Box(modifier.size(36.dp)) {
        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = Color.Black.copy(alpha = 0.75f), modifier = Modifier.size(36.dp))
        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = Color.White, modifier = Modifier.padding(2.dp).size(32.dp))
    }
}

@Composable
private fun ColumnsContent(grid: List<CellState>, onFill: (Int) -> Unit) {
    val clues = listOf("1", "3", "1")
    // The clues sit in the board's own margin, so the squares start at [REACH].
    TapBoard(columns = 3, rows = 3, onTap = onFill) {
        clues.forEachIndexed { row, clue ->
            val label = stringResource(R.string.tutorial_row_clue, clue)
            Text(
                clue, color = TextMuted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.offset(x = (-24).dp, y = PITCH * row + 12.dp).clearAndSetSemantics { contentDescription = label },
            )
        }
        Row(Modifier.offset(y = (-28).dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            clues.forEachIndexed { col, clue ->
                val label = stringResource(R.string.tutorial_column_clue, clue)
                Text(
                    clue, color = if (col == 1) NeonCyan else TextMuted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.width(50.dp).clearAndSetSemantics { contentDescription = label },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            clues.indices.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    clues.indices.forEach { col ->
                        val index = row * 3 + col
                        CellView(grid[index], index, onClick = if (grid[index] == CellState.EMPTY) ({ onFill(index) }) else null)
                    }
                }
            }
        }
        listOf(1, 7).firstOrNull { grid[it] == CellState.EMPTY }?.let { target ->
            PointingHand(Modifier.offset(x = PITCH * (target % 3) + 20.dp, y = PITCH * (target / 3) + 22.dp))
        }
    }
}

/** The last step: what hearts, hints and crystals are for. */
@Composable
private fun GoodToKnow() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Fact(Icons.Rounded.Favorite, DangerRed, R.string.tutorial_hearts_title, R.string.tutorial_hearts_body)
        Fact(Icons.Rounded.Lightbulb, GameGold, R.string.tutorial_hints_title, R.string.tutorial_hints_body)
        Fact(Icons.Rounded.Diamond, NeonCyan, R.string.tutorial_crystals_title, R.string.tutorial_crystals_body)
    }
}

@Composable
private fun Fact(icon: ImageVector, tint: Color, title: Int, body: Int) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        }
        Column {
            Text(stringResource(title), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
            Text(stringResource(body), color = TextSecondary, fontSize = 14.sp, fontFamily = AppFont)
        }
    }
}

/** A practice cell, read as "Square 2, empty". The row or board takes the touches; [onClick] is for screen readers. */
@Composable
private fun CellView(state: CellState, index: Int, onClick: (() -> Unit)? = null) {
    val stateLabel = stringResource(
        when (state) {
            CellState.EMPTY -> R.string.board_empty
            CellState.CYAN -> R.string.board_filled
            CellState.PURPLE -> R.string.color_purple
            CellState.GOLD -> R.string.color_gold
            CellState.CROSS -> R.string.board_crossed
        }
    )
    val cellLabel = stringResource(R.string.tutorial_square_state, index + 1, stateLabel)
    Box(
        Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when (state) {
                    CellState.EMPTY -> SurfaceDark
                    CellState.CYAN -> NeonCyan
                    CellState.PURPLE -> PurpleAccent
                    CellState.GOLD -> GameGold
                    CellState.CROSS -> SurfaceDark
                }
            )
            .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
            .clearAndSetSemantics {
                contentDescription = cellLabel
                if (onClick != null) this.onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center
    ) {
        if (state == CellState.CROSS) {
            Text("✕", color = DangerRed, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ToolButton(tool: Tool, isSelected: Boolean, color: Color, showsHand: Boolean = false, onClick: () -> Unit) {
    val label = stringResource(
        when (tool) {
            Tool.FILL -> R.string.game_fill
            Tool.CROSS -> R.string.game_cross_tool
            Tool.PURPLE -> R.string.tutorial_tool_purple
            Tool.GOLD -> R.string.tutorial_tool_gold
        }
    )
    Box {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(if (isSelected) color.copy(alpha = 0.2f) else Color.Transparent)
            .border(
                2.dp,
                if (isSelected) (if (color == Color.Transparent) TextPrimary else color) else BorderDark,
                CircleShape
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
                role = Role.RadioButton
                this.onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center
    ) {
        when (tool) {
            Tool.FILL, Tool.PURPLE, Tool.GOLD -> {
                Box(Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (tool == Tool.FILL) NeonCyan else if (tool == Tool.PURPLE) PurpleAccent else GameGold))
            }
            Tool.CROSS -> {
                Text("✕", color = DangerRed, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (showsHand) PointingHand(Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 16.dp))
    }
}

@Composable
private fun StepDots(count: Int = STEPS, current: Int) {
    // The step is read from the "ADIM x / 4" label, so the dots are decoration.
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clearAndSetSemantics { }) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (i == current) NeonCyan else SurfaceVariantDark)
            )
        }
    }
}

private fun Modifier.rippleClickable(onClick: () -> Unit): Modifier = rippleClickable(Role.Button, onClick)

private fun Modifier.rippleClickable(role: Role?, onClick: () -> Unit): Modifier = composed {
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(color = Color(0xFF0D0D10)),
        role = role,
        onClick = onClick
    )
}
