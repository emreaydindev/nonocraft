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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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

    // Animation for hand
    val handX = remember { Animatable(0f) }
    val page = pagerState.currentPage
    /** The purple squares are done and gold isn't picked yet: the hand points at the gold button. */
    val needsGold = grid3.count { it != CellState.EMPTY } == 3 && selectedTool != Tool.GOLD
    val reduceMotion = rememberReduceMotion()

    LaunchedEffect(page, grid3.count { it != CellState.EMPTY }) {
        // Reduce Motion: the hand rests at the start of the stroke instead of sweeping over and over.
        if (reduceMotion) {
            handX.snapTo(if (page == COLOUR_PAGE) (grid3.count { it != CellState.EMPTY } * 150).toFloat() else 0f)
            return@LaunchedEffect
        }
        if (page == 0) {
            while (true) {
                handX.animateTo(150f, tween(1200, easing = LinearOutSlowInEasing))
                delay(400.milliseconds)
                handX.snapTo(0f)
            }
        } else if (page == COLOUR_PAGE) {
            val filledCount = grid3.count { it != CellState.EMPTY }
            val startX = (filledCount * 150).toFloat()
            val endX = startX + 150f
            
            handX.snapTo(startX)
            if (filledCount < 5) {
                while (true) {
                    handX.animateTo(endX, tween(800, easing = LinearOutSlowInEasing))
                    delay(300.milliseconds)
                    handX.snapTo(startX)
                }
            }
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
                        0 -> Step1Content(grid1, handX.value) {
                            val nextIdx = grid1.indexOfFirst { it == CellState.EMPTY }
                            if (nextIdx != -1) {
                                grid1[nextIdx] = CellState.CYAN
                                if (grid1.all { it == CellState.CYAN }) {
                                    scope.launch { delay(600.milliseconds); pagerState.animateScrollToPage(1) }
                                }
                            }
                        }
                        1 -> Step2Content(grid2, showsHand = selectedTool == Tool.CROSS && grid2[1] == CellState.EMPTY) { idx ->
                            if (selectedTool != Tool.CROSS || idx != 1) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else {
                                grid2[1] = CellState.CROSS
                                scope.launch { delay(800.milliseconds); selectedTool = Tool.FILL; pagerState.animateScrollToPage(2) }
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
                        COLOUR_PAGE -> Step3Content(grid3, handX.value, showsHand = !needsGold && grid3.any { it == CellState.EMPTY }) {
                            val nextEmptyIdx = grid3.indexOfFirst { it == CellState.EMPTY }
                            if (nextEmptyIdx != -1) {
                                val requiredTool = if (nextEmptyIdx < 3) Tool.PURPLE else Tool.GOLD
                                if (selectedTool == requiredTool) {
                                    grid3[nextEmptyIdx] = if (requiredTool == Tool.PURPLE) CellState.PURPLE else CellState.GOLD
                                    if (grid3.all { it != CellState.EMPTY }) {
                                        scope.launch { delay(600.milliseconds); pagerState.animateScrollToPage(LAST_PAGE) }
                                    }
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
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
                        ToolButton(Tool.PURPLE, selectedTool == Tool.PURPLE, PurpleAccent) { selectedTool = Tool.PURPLE }
                        Spacer(Modifier.width(16.dp))
                        ToolButton(Tool.GOLD, selectedTool == Tool.GOLD, GameGold, showsHand = needsGold) { selectedTool = Tool.GOLD }
                    }
                }
            }
        }
    }
}

@Composable
private fun Step1Content(grid: List<CellState>, handOffset: Float, onFill: () -> Unit) {
    val clueLabel = stringResource(R.string.tutorial_row_clue, "4")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("4", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier
            .padding(end = 16.dp)
            .clearAndSetSemantics { contentDescription = clueLabel })
        Box {
            if (grid.any { it == CellState.EMPTY }) PointingHand(Modifier
                .offset { IntOffset((handOffset / 150f * 54.dp.toPx()).roundToInt() + 12.dp.roundToPx(), 20.dp.roundToPx()) }
                .zIndex(2f))
            SlideRow(grid, onFill)
        }
    }
}

@Composable
private fun Step2Content(grid: List<CellState>, showsHand: Boolean, onCross: (Int) -> Unit) {
    val clueLabel = stringResource(R.string.tutorial_row_clue, "1, 3")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier
            .padding(end = 16.dp)
            .clearAndSetSemantics { contentDescription = clueLabel }) {
            Text("1", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("3", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Box {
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
private fun Step3Content(grid: List<CellState>, handOffset: Float, showsHand: Boolean, onFill: () -> Unit) {
    val clueLabel = stringResource(
        R.string.tutorial_row_clue,
        stringResource(R.string.board_clue_part, 3, stringResource(R.string.color_purple)) + ", " +
            stringResource(R.string.board_clue_part, 2, stringResource(R.string.color_gold))
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier
            .padding(end = 16.dp)
            .clearAndSetSemantics { contentDescription = clueLabel }) {
            Text("3", color = PurpleAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("2", color = GameGold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Box {
            if (showsHand) PointingHand(Modifier
                .offset { IntOffset((handOffset / 150f * 54.dp.toPx()).roundToInt() + 12.dp.roundToPx(), 20.dp.roundToPx()) }
                .zIndex(2f))
            SlideRow(grid, onFill)
        }
    }
}

/**
 * Squares that only a sliding finger fills: everything up to the finger, so a fast swipe works too. A tap
 * says to slide instead of filling (screen readers fill square by square).
 */
@Composable
private fun SlideRow(grid: List<CellState>, onFill: () -> Unit) {
    val currentFill by rememberUpdatedState(onFill)
    var tapped by remember { mutableStateOf(false) }
    val filled = grid.count { it != CellState.EMPTY }
    LaunchedEffect(filled) { if (filled > 0) tapped = false }
    Column {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val reached = (change.position.x / 54.dp.toPx()).toInt().coerceIn(0, grid.lastIndex)
                        // Stops at a square the tool in hand can't fill.
                        while (true) {
                            val before = grid.count { it != CellState.EMPTY }
                            if (before > reached) break
                            currentFill()
                            if (grid.count { it != CellState.EMPTY } == before) break
                        }
                    }
                }
                .pointerInput(Unit) { detectTapGestures { tapped = true } },
        ) {
            grid.forEachIndexed { i, state ->
                CellView(state, i, onClick = if (i == filled) onFill else null, tappable = false)
            }
        }
        Text(
            stringResource(R.string.tutorial_slide_hint),
            color = NeonCyan, fontSize = 13.sp, fontFamily = AppFont,
            modifier = Modifier.padding(top = 30.dp).alpha(if (tapped) 1f else 0f).then(if (tapped) Modifier else Modifier.clearAndSetSemantics { }),
        )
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Spacer(Modifier.width(24.dp))
            clues.forEachIndexed { col, clue ->
                val label = stringResource(R.string.tutorial_column_clue, clue)
                Text(
                    clue, color = if (col == 1) NeonCyan else TextMuted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.width(50.dp).clearAndSetSemantics { contentDescription = label },
                )
            }
        }
        clues.forEachIndexed { row, clue ->
            val label = stringResource(R.string.tutorial_row_clue, clue)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    clue, color = TextMuted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(24.dp).clearAndSetSemantics { contentDescription = label },
                )
                clues.indices.forEach { col ->
                    val index = row * 3 + col
                    CellView(grid[index], index, onClick = if (grid[index] == CellState.EMPTY) ({ onFill(index) }) else null)
                }
            }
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

/** A practice cell, read as "Square 2, empty". Not [tappable]: only screen readers get [onClick]. */
@Composable
private fun CellView(state: CellState, index: Int, onClick: (() -> Unit)? = null, tappable: Boolean = true) {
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
            .then(if (onClick != null && tappable) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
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
