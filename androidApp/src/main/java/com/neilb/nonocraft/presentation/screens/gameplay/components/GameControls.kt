package com.neilb.nonocraft.presentation.screens.gameplay.components

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import com.neilb.nonocraft.domain.model.ThemePalettes
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import android.os.SystemClock
import com.neilb.nonocraft.presentation.screens.gameplay.StickPacer
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt
import androidx.core.graphics.toColorInt
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.ripple

@Composable
fun AnalogStick(
    onMove: (dRow: Int, dCol: Int) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    cursorDescription: String,
    modifier: Modifier = Modifier
) {
    // TalkBack: the stick is the board cursor; actions move it a cell at a time and the place button
    // then fills, crosses or clears the cell under it.
    fun step(dRow: Int, dCol: Int): Boolean {
        onFocusChange(true)
        onMove(dRow, dCol)
        onFocusChange(false)
        return true
    }
    val res = LocalContext.current.resources
    val stickSize = 100.dp
    val thumbSize = 44.dp
    val maxRadiusPx = with(LocalDensity.current) { ((stickSize - thumbSize) / 2).toPx() }

    var thumbOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    val currentOnMove by rememberUpdatedState(onMove)

    // The shared StickPacer sets the pace: one cell per flick, then a steady step while held, as on iOS.
    LaunchedEffect(isDragging) {
        if (!isDragging) return@LaunchedEffect
        val pacer = StickPacer()
        while (isActive) {
            pacer.update(thumbOffset.x / maxRadiusPx, thumbOffset.y / maxRadiusPx, SystemClock.uptimeMillis())
                ?.let { currentOnMove(it.dRow, it.dCol) }
            delay(16.milliseconds)
        }
    }

    Box(
        modifier = modifier
            .size(stickSize)
            .clip(CircleShape)
            .background(SurfaceDark.copy(alpha = 0.5f))
            .border(2.dp, BorderDark, CircleShape)
            .clearAndSetSemantics {
                contentDescription = res.getString(R.string.game_cursor)
                stateDescription = cursorDescription
                customActions = listOf(
                    CustomAccessibilityAction(res.getString(R.string.game_move_up)) { step(-1, 0) },
                    CustomAccessibilityAction(res.getString(R.string.game_move_down)) { step(1, 0) },
                    CustomAccessibilityAction(res.getString(R.string.game_move_left)) { step(0, -1) },
                    CustomAccessibilityAction(res.getString(R.string.game_move_right)) { step(0, 1) },
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        isDragging = true
                        onFocusChange(true) // İmleci Göster
                    },
                    onDragEnd = {
                        isDragging = false
                        thumbOffset = Offset.Zero
                        onFocusChange(false) // 3 saniyelik gizlenme sayacını başlat
                    },
                    onDragCancel = {
                        isDragging = false
                        thumbOffset = Offset.Zero
                        onFocusChange(false)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val newOffset = thumbOffset + dragAmount
                        thumbOffset = if (newOffset.getDistance() > maxRadiusPx) {
                            newOffset.copy(
                                x = (newOffset.x / newOffset.getDistance()) * maxRadiusPx,
                                y = (newOffset.y / newOffset.getDistance()) * maxRadiusPx
                            )
                        } else {
                            newOffset
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(8.dp).offset(y = -30.dp).clip(CircleShape).background(BorderDark))
        Box(modifier = Modifier.size(8.dp).offset(y = 30.dp).clip(CircleShape).background(BorderDark))
        Box(modifier = Modifier.size(8.dp).offset(x = -30.dp).clip(CircleShape).background(BorderDark))
        Box(modifier = Modifier.size(8.dp).offset(x = 30.dp).clip(CircleShape).background(BorderDark))

        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.x.roundToInt(), thumbOffset.y.roundToInt()) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(SurfaceVariantDark)
                .border(1.dp, TextPrimary.copy(alpha = 0.3f), CircleShape)
        )
    }
}

@Composable
fun GameActionButtons(
    onPlacePressed: (Boolean) -> Unit,
    onHintAction: () -> Unit,
    /** Shown on the button: a count, "∞", or null in Hardcore (no hints). */
    hintCount: String?,
    hintLabel: String,
    isHintEnabled: Boolean,
    selectedColor: Color,
    isCrossMode: Boolean,
    modifier: Modifier = Modifier
) {
    val placeLabel = stringResource(if (isCrossMode) R.string.game_place_cross else R.string.game_place_fill)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SurfaceDark)
                .border(2.dp, NeonCyan.copy(alpha = if (isHintEnabled) 0.5f else 0.15f), CircleShape)
                .rippleClickable { onHintAction() }
                .clearAndSetSemantics {
                    contentDescription = hintLabel
                    role = Role.Button
                    if (!isHintEnabled) disabled()
                    onClick { onHintAction(); true }
                },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val hintTint = if (isHintEnabled) NeonCyan else NeonCyan.copy(alpha = 0.3f)
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = hintTint, modifier = Modifier.size(24.dp))
                if (hintCount != null) Text(
                    text = hintCount,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    fontSize = 18.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background((if (isCrossMode) DangerRed else selectedColor).copy(alpha = 0.15f))
                .border(3.dp, if (isCrossMode) DangerRed else selectedColor, CircleShape)
                // Held, it keeps placing while the stick moves; for TalkBack a double tap places once.
                .clearAndSetSemantics {
                    contentDescription = placeLabel
                    role = Role.Button
                    onClick { onPlacePressed(true); onPlacePressed(false); true }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            onPlacePressed(true)
                            tryAwaitRelease()
                            onPlacePressed(false)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val tint = if (isCrossMode) DangerRed else selectedColor
            Icon(if (isCrossMode) Icons.Rounded.Close else Icons.Rounded.Edit, contentDescription = null, tint = tint, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
fun ToolPaletteBar(
    paletteColors: List<Color>,
    /** 1-based palette colours this puzzle really uses; the others get no button. */
    usedColors: List<Int>,
    /** Colours with no cell left to fill: crossed out and no longer selectable. */
    finishedColors: List<Int>,
    colorLabels: List<String>,
    selectedColorIndex: Int,
    isCrossMode: Boolean,
    onColorSelected: (Int) -> Unit,
    onCrossSelected: () -> Unit,
    modifier: Modifier = Modifier,
    showColorPatterns: Boolean = false,
) {
    // Wraps onto more lines when the palette is wider than the space (narrow outer screens, the
    // control column beside the board).
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToolItem(
            color = Color.Transparent,
            label = stringResource(R.string.game_cross_tool),
            isCross = true,
            isSelected = isCrossMode,
            onClick = onCrossSelected
        )
        usedColors.forEach { actualColorIndex ->
            val index = actualColorIndex - 1
            val color = paletteColors.getOrNull(index) ?: return@forEach
            ToolItem(
                color = color,
                label = colorLabels.getOrNull(index) ?: stringResource(R.string.game_color_n, actualColorIndex),
                isCross = false,
                isSelected = !isCrossMode && selectedColorIndex == actualColorIndex,
                onClick = { onColorSelected(actualColorIndex) },
                isFinished = actualColorIndex in finishedColors,
                glyphIndex = actualColorIndex.takeIf { showColorPatterns && usedColors.size > 1 }
            )
        }
    }
}

@Composable
private fun ToolItem(
    color: Color,
    label: String,
    isCross: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    glyphIndex: Int? = null,
    isFinished: Boolean = false,
) {
    val finishedLabel = stringResource(R.string.game_color_finished)
    val swatchAlpha by animateFloatAsState(if (isFinished) 0.35f else 1f, label = "swatch")
    val crossed by animateFloatAsState(if (isFinished) 1f else 0f, label = "crossed")
    val strike = TextSecondary
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(if (isSelected) (if (isCross) DangerRed.copy(alpha = 0.2f) else color.copy(alpha = 0.2f)) else Color.Transparent)
            .border(2.dp, if (isSelected) (if (isCross) DangerRed else color) else BorderDark, CircleShape)
            .selectable(selected = isSelected, enabled = !isFinished, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
                role = Role.RadioButton
                if (isFinished) { stateDescription = finishedLabel; disabled() } else onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isCross) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = DangerRed, modifier = Modifier.size(28.dp))
        } else {
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            Canvas(
                Modifier
                    .size(28.dp)
                    .alpha(swatchAlpha)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
                    // Dark swatches (e.g. black) vanish on the dark bar without an outline, as on iOS.
                    .then(if (color.luminance() < 0.2f) Modifier.border(1.dp, TextPrimary.copy(alpha = 0.5f), RoundedCornerShape(4.dp)) else Modifier)
            ) {
                if (glyphIndex != null) {
                    val inset = size.minDimension * 0.22f
                    drawPaletteGlyph(
                        glyphIndex,
                        Rect(Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset)),
                        PaletteGlyph.contrastOn(color), textMeasurer, Density(density.density, 1f)
                    )
                }
            }
            if (crossed > 0f) Canvas(Modifier.size(34.dp)) {
                val end = size.width * crossed
                val width = 3.dp.toPx()
                drawLine(strike, Offset.Zero, Offset(end, end), width, StrokeCap.Round)
                drawLine(strike, Offset(size.width, 0f), Offset(size.width - end, end), width, StrokeCap.Round)
            }
        }
    }
}

/** A puzzle's colours as the board shows them in the current theme, colour 1 first (`ThemePalettes.gameInks`). */
fun List<String>.toBoardColors(): List<Color> =
    ThemePalettes.gameInks(map { it.toArgbOrGray() }, AppPalette.current).map { Color(it) }

/** The same colours in the finished picture (`ThemePalettes.pictureInks`). */
fun List<String>.toPictureColors(): List<Color> =
    ThemePalettes.pictureInks(map { it.toArgbOrGray() }, AppPalette.current).map { Color(it) }

internal fun String.toArgbOrGray(): Long = runCatching { toColorInt().toLong() and 0xFFFFFFFFL }.getOrDefault(0xFF888888)

private fun Modifier.rippleClickable(onClick: () -> Unit): Modifier = composed {
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = ripple(color = Color(0xFF0D0D10)), onClick = onClick)
}