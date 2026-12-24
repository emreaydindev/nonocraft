package com.neilb.nonocraft.presentation.screens.crafting

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary

/** Any colour for the palette: a saturation and brightness square over a hue bar. [onPick] gets `#RRGGBB`. */
@Composable
internal fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by rememberSaveable { mutableFloatStateOf(start[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(start[1]) }
    var brightness by rememberSaveable { mutableFloatStateOf(start[2]) }
    val color = Color.hsv(hue, saturation, brightness)
    val shadeLabel = stringResource(R.string.crafting_color_shade)
    val hueLabel = stringResource(R.string.crafting_color_hue)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.crafting_add_color), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Canvas(
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)).testTag("color_shade")
                        .semantics { contentDescription = shadeLabel }
                        .dragPicker { x, y -> saturation = x; brightness = 1f - y },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    marker(Offset(saturation * size.width, (1f - brightness) * size.height))
                }
                Canvas(
                    Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(16.dp)).testTag("color_hue")
                        .semantics {
                            contentDescription = hueLabel
                            progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
                            setProgress { hue = it.coerceIn(0f, 360f); true }
                        }
                        .dragPicker { x, _ -> hue = x * 360f },
                ) {
                    drawRect(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }))
                    marker(Offset(hue / 360f * size.width, size.height / 2))
                }
                Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).background(color).border(1.dp, BorderDark, RoundedCornerShape(12.dp)))
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick("#%06X".format(java.util.Locale.ROOT, color.toArgb() and 0xFFFFFF)) }) {
                Text(stringResource(R.string.crafting_add_color_confirm), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = TextSecondary, fontFamily = AppFont) } },
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.marker(at: Offset) {
    val r = 10.dp.toPx()
    val c = Offset(at.x.coerceIn(r, size.width - r), at.y.coerceIn(r, size.height - r))
    drawCircle(Color.Black.copy(alpha = 0.5f), r + 1.dp.toPx(), c, style = Stroke(4.dp.toPx()))
    drawCircle(Color.White, r, c, style = Stroke(2.5.dp.toPx()))
}

/** Touch or drag anywhere: [onMove] gets the finger's place as 0..1 fractions. */
private fun Modifier.dragPicker(onMove: (Float, Float) -> Unit) = pointerInput(Unit) {
    fun report(p: Offset) = onMove((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
    awaitEachGesture {
        val down = awaitFirstDown()
        report(down.position)
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            change.consume()
            report(change.position)
        }
    }
}
