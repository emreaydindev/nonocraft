package com.neilb.nonocraft.presentation.screens.gameplay.components

import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.components.PICTURE_MARGIN
import com.neilb.nonocraft.presentation.components.FramedPicture
import com.neilb.nonocraft.domain.model.Avatar
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.SoundEffect
import com.neilb.nonocraft.presentation.audio.LocalAppAudio
import com.neilb.nonocraft.presentation.screens.gameplay.WinCelebration
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.LocalAppPreferences
import com.neilb.nonocraft.presentation.theme.NeonCyan
import kotlinx.coroutines.delay

/**
 * The solved picture, appearing cell by cell in a diagonal wave (shared [WinCelebration] timing).
 * Decorative: the win dialog's title and rating carry the meaning for TalkBack.
 */
@Composable
fun WinPictureReveal(grid: List<List<Int>>, paletteHex: List<String>, backgroundHex: String?, animate: Boolean, side: Dp = 144.dp) {
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) progress.animateTo(1f, tween(WinCelebration.REVEAL_MILLIS, easing = LinearEasing))
    }
    if (progress.value >= 1f) {
        val art = remember(grid, paletteHex, backgroundHex) { Avatar(grid, paletteHex.map { it.toArgbOrGray() }, backgroundHex?.toArgbOrGray()) }
        FramedPicture(art, Modifier.size(side).border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).clearAndSetSemantics { })
        return
    }
    val colors = remember(paletteHex, backgroundHex) { if (backgroundHex != null) paletteHex.map { Color(it.toArgbOrGray()) } else paletteHex.toPictureColors() }
    val paper = backgroundHex?.let { Color(it.toArgbOrGray()) }
    val shape = RoundedCornerShape(12.dp)
    Canvas(
        modifier = Modifier
            .size(side)
            .clip(shape)
            .background(paper ?: SurfaceVariantDark)
            .border(1.dp, NeonCyan.copy(alpha = 0.6f), shape)
            .padding(side * PICTURE_MARGIN)
            .clearAndSetSemantics { },
    ) {
        val n = grid.size.coerceAtLeast(1)
        val cell = size.minDimension / n
        for (r in grid.indices) for (c in grid[r].indices) {
            val value = grid[r][c]
            if (value <= 0) continue
            val p = WinCelebration.cellProgress(r, c, n, progress.value)
            if (p <= 0f) continue
            // Ease out: cells pop to full size quickly, then settle.
            val eased = 1f - (1f - p) * (1f - p)
            val drawn = cell * (0.4f + 0.6f * eased)
            val inset = (cell - drawn) / 2f
            drawRoundRect(
                color = (colors.getOrNull(value - 1) ?: NeonCyan).copy(alpha = eased),
                topLeft = Offset(c * cell + inset, r * cell + inset),
                size = Size(drawn, drawn),
                cornerRadius = CornerRadius(drawn * 0.15f * (1f - eased)),
            )
        }
    }
}

/**
 * 1–3 stars that light up one at a time after the reveal, each with the star sound and a light tap.
 * When the server's rating replaces the local one, the lit count follows it. Read as one stop.
 */
@Composable
fun CelebrationStars(rating: Int, animate: Boolean, starSize: Dp = 40.dp) {
    val description = pluralStringResource(R.plurals.rating_a11y, rating, rating)
    val audio = LocalAppAudio.current
    val haptic = LocalHapticFeedback.current
    val vibration = LocalAppPreferences.current.vibration
    val start = remember { SystemClock.uptimeMillis() }
    var lit by remember { mutableIntStateOf(if (animate) 0 else rating) }
    LaunchedEffect(rating) {
        if (!animate) {
            lit = rating
            return@LaunchedEffect
        }
        if (lit > rating) lit = rating
        while (lit < rating) {
            val due = start + WinCelebration.starDelayMillis(lit)
            delay((due - SystemClock.uptimeMillis()).coerceAtLeast(0))
            lit += 1
            audio?.play(SoundEffect.STAR)
            if (vibration) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(3) { index ->
            val isLit = index < lit
            val scale by animateFloatAsState(
                targetValue = if (isLit || !animate) 1f else 0.7f,
                animationSpec = spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium),
                label = "star$index",
            )
            Icon(
                imageVector = if (isLit) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (isLit) GameGold else GameGold.copy(alpha = 0.35f),
                modifier = Modifier.size(starSize).scale(scale),
            )
        }
    }
}

/** Neon confetti falling once over the win dialog. Nothing at all with Remove animations on. */
@Composable
fun ConfettiLayer(animate: Boolean, modifier: Modifier = Modifier) {
    if (!animate) return
    val pieces = remember { WinCelebration.confetti() }
    val colors = remember { pieces.map { Color(it.colorArgb.toInt()) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(WinCelebration.CONFETTI_MILLIS, easing = LinearEasing)) }
    if (t.value >= 1f) return
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val base = 8.dp.toPx()
        pieces.forEachIndexed { i, piece ->
            val frame = piece.frame(t.value) ?: return@forEachIndexed
            val w = base * piece.size
            val h = w * 1.7f
            val center = Offset(frame.x * size.width, frame.y * size.height)
            rotate(frame.rotationDegrees, pivot = center) {
                drawRect(
                    color = colors[i].copy(alpha = frame.alpha),
                    topLeft = Offset(center.x - w / 2, center.y - h / 2),
                    size = Size(w, h),
                )
            }
        }
    }
}
