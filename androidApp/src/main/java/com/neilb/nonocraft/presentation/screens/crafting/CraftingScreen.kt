package com.neilb.nonocraft.presentation.screens.crafting

import androidx.compose.material3.TooltipState
import androidx.compose.foundation.text.TextAutoSize
import com.neilb.nonocraft.presentation.components.MadeWithLabel
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.DangerRed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import android.text.format.DateUtils
import com.neilb.nonocraft.presentation.screens.gameplay.components.rememberColorPatternSetting
import com.neilb.nonocraft.presentation.screens.gameplay.components.rememberBoardSpeech
import com.neilb.nonocraft.presentation.screens.gameplay.components.drawPaletteGlyph
import com.neilb.nonocraft.presentation.screens.gameplay.components.PaletteGlyph
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.accessibility.rememberAccessibilityEnabled
import com.neilb.nonocraft.presentation.components.EmailVerificationDialog
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.domain.engine.EditorCheck
import com.neilb.nonocraft.domain.engine.EditorTool
import com.neilb.nonocraft.domain.engine.MirrorMode
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.BrightGreen
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import org.koin.androidx.compose.koinViewModel

private val BoardLine = Color(0xFFB8B8C0)
private val BoardMajorLine = Color(0xFF008C7A)
/** Orange-red: visible on the white background and on every palette colour. */
private val UnresolvedMark = Color(0xFFFF5A1F)

/** The crafting editor (D§4): drafts stay on the device until the board is published. */
@Composable
fun CraftingScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit,
    onNavigateToSignIn: () -> Unit = {},
    draftId: String? = null,
    viewModel: CraftingViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(draftId) { viewModel.onEvent(CraftingUiEvent.Open(draftId)) }
    // Leaving or backgrounding the screen keeps the work.
    LifecycleResumeEffect(viewModel) { onPauseOrDispose { viewModel.onEvent(CraftingUiEvent.Leave) } }
    LaunchedEffect(state.showPaywall) {
        if (state.showPaywall) {
            viewModel.onEvent(CraftingUiEvent.PaywallShown)
            onNavigateToPremium()
        }
    }
    CraftingContent(state, viewModel::onEvent, onNavigateBack, onNavigateToSignIn)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CraftingContent(
    state: CraftingUiState,
    onEvent: (CraftingUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSignIn: () -> Unit = {},
) {
    var showDrafts by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(BackgroundDark)) {
        GridBackground()
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back), tint = TextPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.crafting_title),
                        color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                        maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 20.sp),
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        when {
                            state.isDirty -> stringResource(R.string.crafting_unsaved)
                            state.lastSavedAt != null -> stringResource(R.string.crafting_saved)
                            else -> ""
                        },
                        color = TextMuted, fontSize = 12.sp, fontFamily = AppFont,
                    )
                }
                IconButton(onClick = { showDrafts = true }) {
                    Icon(Icons.Rounded.FolderOpen, stringResource(R.string.crafting_drafts), tint = TextPrimary)
                }
                TextButton(onClick = { onEvent(CraftingUiEvent.Save) }, enabled = state.canSave) {
                    Text(stringResource(R.string.crafting_save), color = if (state.canSave) NeonCyan else TextMuted, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
                val publishUnavailable = stringResource(R.string.crafting_publish_unavailable)
                Button(
                    onClick = { onEvent(CraftingUiEvent.OpenPublish) },
                    enabled = state.canPublish,
                    colors = neonButtonColors(),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = if (state.canPublish) Modifier else Modifier.semantics { stateDescription = publishUnavailable },
                ) {
                    Text(stringResource(R.string.crafting_publish), fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }

            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 600.dp && maxWidth > maxHeight * 0.9f
                if (wide) {
                    Row(Modifier.fillMaxSize().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                            MessageLine(state, onEvent)
                            Spacer(Modifier.height(8.dp))
                            EditorBoard(state, onEvent, Modifier.weight(1f).aspectRatio(1f, matchHeightConstraintsFirst = true))
                        }
                        Column(Modifier.width(360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Controls(state, onEvent)
                        }
                    }
                } else {
                    val pageScroll = rememberScrollState()
                    // The AI buttons are at the bottom, its progress and answer at the board.
                    LaunchedEffect(state.ai.isRunning, state.ai.error) {
                        if (state.ai.isRunning || state.ai.error != null) pageScroll.animateScrollTo(0)
                    }
                    Column(
                        Modifier.fillMaxSize().verticalScroll(pageScroll).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MessageLine(state, onEvent)
                        EditorBoard(state, onEvent, Modifier.widthIn(max = 560.dp).fillMaxWidth().aspectRatio(1f))
                        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Controls(state, onEvent)
                        }
                    }
                }
            }
        }
    }

    state.publish?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { onEvent(CraftingUiEvent.DismissPublish) },
            sheetState = rememberBusySheetState(isBusy = sheet.isPublishing),
            containerColor = SurfaceDark,
        ) {
            PublishSheetContent(state, sheet, onEvent, onSignIn = { onEvent(CraftingUiEvent.DismissPublish); onNavigateToSignIn() })
            if (sheet.needsEmailVerification) {
                EmailVerificationDialog(
                    onVerified = { onEvent(CraftingUiEvent.EmailVerified) },
                    onDismiss = { onEvent(CraftingUiEvent.DismissEmailVerification) },
                )
            }
        }
    }

    AiPromptSheet(state, onEvent)
    AiPhotoFlow(state, onEvent)

    if (showDrafts) {
        ModalBottomSheet(onDismissRequest = { showDrafts = false }, containerColor = SurfaceDark) {
            DraftsList(
                state = state,
                onOpen = { id -> onEvent(CraftingUiEvent.OpenDraft(id)); showDrafts = false },
                onNew = { onEvent(CraftingUiEvent.NewBoard); showDrafts = false },
                onDelete = { id -> onEvent(CraftingUiEvent.DeleteDraft(id)) },
            )
        }
    }
}

/** The line above the board. Its height never changes, so the board stays where it is while drawing. */
@Composable
private fun MessageLine(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    val twoLines = with(LocalDensity.current) { 40.sp.toDp() }
    Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().height(maxOf(48.dp, twoLines)), contentAlignment = Alignment.CenterStart) {
        val showsAi = !state.ai.isRunning && (state.ai.error != null || state.ai.notice != null)
        if (showsAi) AiStatus(state, onEvent) else CheckLine(state, onEvent)
    }
}

@Composable
private fun CheckLine(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CheckStatus(state.check, Modifier.weight(1f))
        if (state.canAskAiHint) {
            TextButton(onClick = { onEvent(CraftingUiEvent.AskAiHint) }, enabled = !state.ai.isRunning, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Rounded.AutoFixHigh, null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.crafting_ai_hint), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
            }
        }
        if (state.canShowGuessCells) {
            IconButton(onClick = { onEvent(CraftingUiEvent.ToggleGuessCells) }, enabled = !state.ai.isRunning) {
                Icon(
                    if (state.showsGuessCells) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    stringResource(if (state.showsGuessCells) R.string.crafting_guess_hide else R.string.crafting_guess_show),
                    tint = GameGold, modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckStatus(check: EditorCheck?, modifier: Modifier = Modifier) {
    val (icon, color, text) = when (check?.status) {
        null -> Triple(null, TextMuted, stringResource(R.string.crafting_check_running))
        EditorCheck.Status.Empty -> Triple(null, TextMuted, stringResource(R.string.crafting_check_empty))
        EditorCheck.Status.EmptyLines -> Triple(Icons.Rounded.WarningAmber, GameGold, pluralStringResource(R.plurals.crafting_check_empty_lines, check.emptyLineCount, check.emptyLineCount))
        EditorCheck.Status.Solvable -> Triple(Icons.Rounded.CheckCircle, BrightGreen, stringResource(R.string.crafting_check_ok))
        EditorCheck.Status.Ambiguous -> Triple(Icons.Rounded.WarningAmber, GameGold, stringResource(R.string.crafting_check_ambiguous))
    }
    Row(
        modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(
            text, color = color, fontFamily = AppFont, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp,
            maxLines = 2, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp),
        )
    }
}

@Composable
private fun EditorBoard(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val size = state.size
    val currentEvent by rememberUpdatedState(onEvent)
    val exposesCells = rememberAccessibilityEnabled()
    val palette = state.paletteArgb.map { Color(it) }
    val unresolved = state.guessCells
    val changedNote = if (state.ai.changedCells.isNotEmpty()) ". " + stringResource(R.string.crafting_ai_changed_a11y, state.ai.changedCells.size) else ""
    val description = stringResource(R.string.crafting_board_a11y, size, size, state.filledCount) + changedNote
    // Shapes only tell colours apart, so a one-colour drawing needs none.
    val patterns = rememberColorPatternSetting().isEnabled && state.isColored
    // The summary sits on the box, 1 dp larger than the cells: TalkBack drops a node its children fully cover.
    BoxWithConstraints(modifier.semantics { contentDescription = description }.padding(1.dp)) {
    val cellDp = maxWidth / size
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(BoardLine)
            .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
            .pointerInput(size) {
                fun cellAt(o: Offset): Pair<Int, Int> {
                    val cell = this.size.width.toFloat() / size
                    return (o.y / cell).toInt().coerceIn(0, size - 1) to (o.x / cell).toInt().coerceIn(0, size - 1)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var last = cellAt(down.position)
                    currentEvent(CraftingUiEvent.StrokeStart(last.first, last.second))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val cell = cellAt(change.position)
                        if (cell != last) {
                            last = cell
                            currentEvent(CraftingUiEvent.StrokeMove(cell.first, cell.second))
                        }
                        change.consume()
                    }
                    currentEvent(CraftingUiEvent.StrokeEnd)
                }
            },
    ) {
        val cell = this.size.width / size
        val gap = if (size > 20) 0.5f else 1f
        val emptyRows = state.markedEmptyRows
        val emptyCols = state.markedEmptyCols
        for (r in 0 until size) for (c in 0 until size) {
            val v = state.cells[r][c]
            // A light "paper" background (palette[0]) so black and dark colours stay visible.
            val color = if (v > 0) palette.getOrElse(v) { Color.Black } else palette.firstOrNull() ?: Color.White
            drawRect(color, Offset(c * cell + gap, r * cell + gap), Size(cell - 2 * gap, cell - 2 * gap))
            if (v == 0 && (r in emptyRows || c in emptyCols)) {
                drawRect(Color(0xFFFFC83D).copy(alpha = 0.45f), Offset(c * cell + gap, r * cell + gap), Size(cell - 2 * gap, cell - 2 * gap))
            }
            if (patterns && v > 0) {
                drawPaletteGlyph(v, Rect(Offset(c * cell, r * cell), Size(cell, cell)).deflate(cell * 0.28f), PaletteGlyph.contrastOn(color))
            }
            if (r * size + c in state.ai.changedCells) {
                drawRect(AiChangedMark, Offset(c * cell + gap, r * cell + gap), Size(cell - 2 * gap, cell - 2 * gap), style = androidx.compose.ui.graphics.drawscope.Stroke(width = maxOf(2f, cell * 0.12f)))
            }
            if (r * size + c in unresolved) {
                val centre = Offset(c * cell + cell / 2, r * cell + cell / 2)
                drawCircle(Color.White, radius = cell * 0.22f, center = centre)
                drawCircle(UnresolvedMark, radius = cell * 0.16f, center = centre)
            }
        }
        // Thicker lines every 5 cells, like the game board.
        for (i in 5 until size step 5) {
            drawLine(BoardMajorLine, Offset(i * cell, 0f), Offset(i * cell, this.size.height), 2.5f)
            drawLine(BoardMajorLine, Offset(0f, i * cell), Offset(this.size.width, i * cell), 2.5f)
        }
    }
    if (state.ai.isRunning) AiBoardProgress(state.ai, onEvent, Modifier.fillMaxSize())
    else if (exposesCells) EditorCellSemantics(state, unresolved, cellDp) { row, col ->
        currentEvent(CraftingUiEvent.StrokeStart(row, col))
        currentEvent(CraftingUiEvent.StrokeEnd)
    }
    }
}

/**
 * Invisible TalkBack nodes, one per cell ("Row 3, column 2" with its colour); a double tap uses the current
 * tool like a touch. They take no touches, so drawing is unchanged (as on the game board).
 */
@Composable
private fun EditorCellSemantics(state: CraftingUiState, unresolved: Collection<Int>, cellDp: Dp, onCell: (Int, Int) -> Unit) {
    val speech = rememberBoardSpeech()
    val palette = state.palette.drop(1)
    val tapLabel = stringResource(R.string.board_mark_with_tool)
    val changedLabel = stringResource(R.string.crafting_cell_changed)
    val unresolvedLabel = stringResource(R.string.crafting_cell_unresolved)
    state.cells.forEachIndexed { row, values ->
        values.forEachIndexed { col, value ->
            val index = row * state.size + col
            val position = speech.cellPosition(row, col)
            val cellState = listOfNotNull(
                speech.cellState(value, palette),
                changedLabel.takeIf { index in state.ai.changedCells },
                unresolvedLabel.takeIf { index in unresolved },
            ).joinToString()
            Box(
                Modifier
                    .offset(cellDp * col, cellDp * row)
                    .size(cellDp)
                    .semantics {
                        contentDescription = position
                        stateDescription = cellState
                        onClick(label = tapLabel) { onCell(row, col); true }
                    },
            )
        }
    }
}

@Composable
private fun Controls(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    DashboardCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var confirmClear by rememberSaveable { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ToolButton(Icons.Rounded.Edit, R.string.crafting_tool_pen, state.tool == EditorTool.Pen) { onEvent(CraftingUiEvent.SelectTool(EditorTool.Pen)) }
                ToolButton(Icons.Rounded.CleaningServices, R.string.crafting_tool_eraser, state.tool == EditorTool.Eraser) { onEvent(CraftingUiEvent.SelectTool(EditorTool.Eraser)) }
                ToolButton(Icons.Rounded.FormatColorFill, R.string.crafting_tool_fill, state.tool == EditorTool.Fill) { onEvent(CraftingUiEvent.SelectTool(EditorTool.Fill)) }
                ToolButton(Icons.Rounded.TableRows, R.string.crafting_tool_row, state.tool == EditorTool.Row) { onEvent(CraftingUiEvent.SelectTool(EditorTool.Row)) }
                ToolButton(Icons.Rounded.ViewColumn, R.string.crafting_tool_column, state.tool == EditorTool.Column) { onEvent(CraftingUiEvent.SelectTool(EditorTool.Column)) }
                MirrorButton(state.mirror) { onEvent(CraftingUiEvent.SetMirror(it)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ToolButton(Icons.AutoMirrored.Rounded.Undo, R.string.crafting_undo, false, enabled = state.canUndo) { onEvent(CraftingUiEvent.Undo) }
                ToolButton(Icons.AutoMirrored.Rounded.Redo, R.string.crafting_redo, false, enabled = state.canRedo) { onEvent(CraftingUiEvent.Redo) }
                Spacer(Modifier.weight(1f))
                ToolButton(Icons.Rounded.Delete, R.string.crafting_clear, false, enabled = state.filledCount > 0, tint = DangerRed) { confirmClear = true }
            }
            if (confirmClear) {
                ConfirmDialog(
                    title = R.string.crafting_clear_title, message = R.string.crafting_clear_message, confirm = R.string.crafting_clear_confirm,
                    onDismiss = { confirmClear = false },
                ) { onEvent(CraftingUiEvent.Clear) }
            }
            if (state.isColored) {
                var pickingColor by rememberSaveable { mutableStateOf(false) }
                val speech = rememberBoardSpeech()
                val patterns = rememberColorPatternSetting().isEnabled
                val colorScroll = rememberScrollState()
                var colorCount by remember { mutableStateOf(state.palette.size) }
                LaunchedEffect(state.palette.size) {
                    // A colour just added sits at the end: show it.
                    if (state.palette.size > colorCount) {
                        withFrameNanos { }
                        colorScroll.animateScrollTo(colorScroll.maxValue)
                    }
                    colorCount = state.palette.size
                }
                // The + stays in view beside the scrolling colours.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.canAddColor) ColorAction(Icons.Rounded.Add, R.string.crafting_add_color) { pickingColor = true }
                    Row(Modifier.weight(1f).horizontalScroll(colorScroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.paletteArgb.drop(1).forEachIndexed { i, argb ->
                            val index = i + 1
                            val selected = index == state.selectedColor && state.tool != EditorTool.Eraser
                            val label = speech.colorLabel(index, state.palette.drop(1))
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (selected) 3.dp else 1.dp, if (selected) NeonCyan else BorderDark, CircleShape)
                                    .rippleClickable(Role.RadioButton) { onEvent(CraftingUiEvent.SelectColor(index)) }
                                    .semantics { contentDescription = label; this.selected = selected },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (patterns) Canvas(Modifier.size(16.dp)) {
                                    drawPaletteGlyph(index, Rect(Offset.Zero, this.size), PaletteGlyph.contrastOn(Color(argb)))
                                }
                            }
                        }
                    }
                }
                if (state.canRemoveColor && state.tool != EditorTool.Eraser) {
                    TextButton(onClick = { onEvent(CraftingUiEvent.RemoveSelectedColor) }) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(state.paletteArgb[state.selectedColor.coerceIn(1, state.paletteArgb.lastIndex)])))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.crafting_remove_color), color = TextSecondary, fontFamily = AppFont, fontSize = 13.sp)
                    }
                }
                if (pickingColor) ColorPickerDialog(
                    initial = Color(state.paletteArgb[state.selectedColor.coerceIn(1, state.paletteArgb.lastIndex)]),
                    onDismiss = { pickingColor = false },
                    onPick = { pickingColor = false; onEvent(CraftingUiEvent.AddColor(it)) },
                )
            }
        }
    }
    DashboardCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.crafting_mode_mono), !state.isColored) { onEvent(CraftingUiEvent.SetColored(false)) }
                Chip(stringResource(R.string.crafting_mode_color), state.isColored) { onEvent(CraftingUiEvent.SetColored(true)) }
            }
            Text(stringResource(R.string.crafting_size), color = TextSecondary, fontFamily = AppFont, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.sizeOptions.forEach { n ->
                    val locked = state.isLocked(n)
                    val lockLabel = stringResource(R.string.crafting_pro_size, n, n)
                    Chip(
                        "$n×$n", n == state.size, locked = locked,
                        modifier = if (locked) Modifier.semantics { contentDescription = lockLabel } else Modifier,
                    ) { onEvent(CraftingUiEvent.SetSize(n)) }
                }
            }
        }
    }
    DashboardCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.title, onValueChange = { onEvent(CraftingUiEvent.SetTitle(it)) },
                label = { Text(stringResource(R.string.crafting_title_hint)) }, singleLine = true,
                colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.description, onValueChange = { onEvent(CraftingUiEvent.SetDescription(it)) },
                label = { Text(stringResource(R.string.crafting_description_hint)) }, minLines = 2, maxLines = 4,
                colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    // After the title: Colorize uses it.
    AiToolsCard(state, onEvent)
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
    focusedBorderColor = NeonCyan, unfocusedBorderColor = BorderDark,
    focusedLabelColor = NeonCyan, unfocusedLabelColor = TextMuted, cursorColor = NeonCyan,
)

/** Tap to use; a long press names the button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolButton(icon: ImageVector, label: Int, selected: Boolean, enabled: Boolean = true, tint: Color = TextPrimary, onClick: () -> Unit) {
    ToolHint(stringResource(label)) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (selected) NeonCyan.copy(alpha = 0.18f) else Color.Transparent,
                contentColor = if (selected) NeonCyan else tint,
                disabledContentColor = TextMuted.copy(alpha = 0.5f),
            ),
            modifier = Modifier.semantics { this.selected = selected },
        ) { Icon(icon, stringResource(label)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolHint(text: String, state: TooltipState = rememberTooltipState(), content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(containerColor = SurfaceVariantDark, contentColor = TextPrimary) { Text(text, fontFamily = AppFont, fontSize = 14.sp) }
        },
        state = state,
        content = content,
    )
}

@Composable
private fun ConfirmDialog(title: Int, message: Int, confirm: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(message), color = TextSecondary, fontFamily = AppFont) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) { Text(stringResource(confirm), color = DangerRed, fontFamily = AppFont, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = TextSecondary, fontFamily = AppFont) } },
    )
}

/** The cyan main button; switched off, its label stays readable. */
@Composable
internal fun neonButtonColors() = ButtonDefaults.buttonColors(
    containerColor = NeonCyan, contentColor = OnNeon,
    disabledContainerColor = SurfaceVariantDark, disabledContentColor = TextSecondary,
)

/** A round button at the end of the palette. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorAction(icon: ImageVector, label: Int, onClick: () -> Unit) {
    ToolHint(stringResource(label)) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(SurfaceVariantDark).border(1.dp, NeonCyan, CircleShape).rippleClickable(Role.Button, onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, stringResource(label), tint = NeonCyan, modifier = Modifier.size(20.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MirrorButton(mirror: MirrorMode, onChange: (MirrorMode) -> Unit) {
    val next = MirrorMode.entries[(mirror.ordinal + 1) % MirrorMode.entries.size]
    val label = stringResource(
        when (mirror) {
            MirrorMode.Off -> R.string.crafting_mirror_off
            MirrorMode.Horizontal -> R.string.crafting_mirror_horizontal
            MirrorMode.Vertical -> R.string.crafting_mirror_vertical
            MirrorMode.Both -> R.string.crafting_mirror_both
        }
    )
    val on = mirror != MirrorMode.Off
    // Four states behind one button: every change says which one is on now.
    val hint = rememberTooltipState()
    var shown by remember { mutableStateOf(mirror) }
    LaunchedEffect(mirror) {
        if (shown != mirror) { shown = mirror; hint.show() }
    }
    ToolHint(label, hint) {
    IconButton(
        onClick = { onChange(next) },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (on) NeonCyan.copy(alpha = 0.18f) else Color.Transparent,
            contentColor = if (on) NeonCyan else TextPrimary,
        ),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Icon(Icons.Rounded.Flip, label)
            if (mirror == MirrorMode.Vertical || mirror == MirrorMode.Both) {
                Text(if (mirror == MirrorMode.Both) "+" else "↕", color = NeonCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, locked: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NeonCyan.copy(alpha = 0.18f) else SurfaceVariantDark)
            .border(1.dp, if (selected) NeonCyan else BorderDark, RoundedCornerShape(10.dp))
            .rippleClickable(Role.RadioButton, onClick)
            .semantics { this.selected = selected; role = Role.RadioButton }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (locked) Icon(Icons.Rounded.Lock, null, tint = GameGold, modifier = Modifier.size(14.dp))
        Text(text, color = if (selected) NeonCyan else if (locked) TextMuted else TextPrimary, fontFamily = AppFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DraftsList(state: CraftingUiState, onOpen: (String) -> Unit, onNew: () -> Unit, onDelete: (String) -> Unit) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    deleting?.let { id ->
        ConfirmDialog(
            title = R.string.crafting_delete_title, message = R.string.crafting_delete_message, confirm = R.string.crafting_delete,
            onDismiss = { deleting = null },
        ) { onDelete(id) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.crafting_drafts), color = TextPrimary, fontFamily = AppFont, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = onNew) {
                Icon(Icons.Rounded.Add, null, tint = NeonCyan)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.crafting_new), color = NeonCyan, fontFamily = AppFont)
            }
        }
        if (state.drafts.isEmpty()) {
            Text(stringResource(R.string.crafting_drafts_empty), color = TextSecondary, fontFamily = AppFont, modifier = Modifier.padding(vertical = 16.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.drafts, key = { it.id }) { d ->
                    val current = d.id == state.draftId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (current) NeonCyan.copy(alpha = 0.10f) else SurfaceVariantDark)
                            .rippleClickable { onOpen(d.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DraftPreview(d, 48.dp)
                        Column(Modifier.weight(1f)) {
                            Text(d.title.ifBlank { stringResource(R.string.crafting_untitled) }, color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${d.size}×${d.size} · " + DateUtils.formatDateTime(
                                    LocalContext.current, d.updatedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
                                ),
                                color = TextMuted, fontFamily = AppFont, fontSize = 12.sp,
                            )
                        }
                        IconButton(onClick = { deleting = d.id }) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.crafting_delete), tint = DangerRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftPreview(d: CraftDraftItem, side: Dp) {
    Canvas(Modifier.size(side).clip(RoundedCornerShape(6.dp)).background(Color(d.paletteArgb.firstOrNull() ?: 0xFFFFFFFF))) {
        val cell = size.width / d.size
        for (r in 0 until d.size) for (c in 0 until d.size) {
            val v = d.cells[r][c]
            if (v > 0) drawRect(Color(d.paletteArgb.getOrElse(v) { 0xFFFFFFFF }), Offset(c * cell, r * cell), Size(cell, cell))
        }
    }
}

@Composable
private fun PublishSheetContent(state: CraftingUiState, sheet: PublishSheet, onEvent: (CraftingUiEvent) -> Unit, onSignIn: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.crafting_publish_title), color = TextPrimary, fontFamily = AppFont, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        when {
            sheet.publishedId != null -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = BrightGreen)
                    Text(stringResource(R.string.crafting_published), color = TextPrimary, fontFamily = AppFont, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                Button(onClick = { onEvent(CraftingUiEvent.DismissPublish) }, modifier = Modifier.fillMaxWidth(), colors = neonButtonColors()) {
                    Text(stringResource(R.string.crafting_publish_done), fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }
            !state.isSignedIn -> {
                Text(stringResource(R.string.crafting_publish_sign_in), color = TextSecondary, fontFamily = AppFont)
                Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth(), colors = neonButtonColors()) {
                    Text(stringResource(R.string.crafting_publish_sign_in_button), fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val cell = size.width / state.size
                            state.cells.forEachIndexed { r, row ->
                                row.forEachIndexed { c, v ->
                                    if (v > 0) drawRect(Color(state.paletteArgb.getOrElse(v) { 0xFF000000 }), Offset(c * cell, r * cell), Size(cell, cell))
                                }
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.crafting_publish_hint), color = TextSecondary, fontFamily = AppFont, fontSize = 13.sp)
                        state.madeWith?.let { MadeWithLabel(it) }
                    }
                }
                OutlinedTextField(
                    value = state.title, onValueChange = { onEvent(CraftingUiEvent.SetTitle(it)) },
                    label = { Text(stringResource(R.string.crafting_title_hint)) }, singleLine = true, enabled = !sheet.isPublishing,
                    supportingText = if (!state.hasTitle) { { Text(stringResource(R.string.crafting_publish_needs_title)) } } else null,
                    colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.description, onValueChange = { onEvent(CraftingUiEvent.SetDescription(it)) },
                    label = { Text(stringResource(R.string.crafting_description_hint)) }, minLines = 2, maxLines = 4, enabled = !sheet.isPublishing,
                    colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                )
                sheet.error?.let {
                    Text(it.message(), color = MaterialTheme.colorScheme.error, fontFamily = AppFont, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                }
                Button(
                    onClick = { onEvent(CraftingUiEvent.Publish) },
                    enabled = state.hasTitle && !sheet.isPublishing,
                    modifier = Modifier.fillMaxWidth(),
                    colors = neonButtonColors(),
                ) {
                    if (sheet.isPublishing) CircularProgressIndicator(Modifier.size(18.dp), color = BackgroundDark, strokeWidth = 2.dp)
                    else Text(stringResource(R.string.crafting_publish), fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
