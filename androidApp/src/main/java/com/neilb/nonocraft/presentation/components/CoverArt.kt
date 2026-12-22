package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.domain.model.ThemePalettes

/** A cover pattern (`coverPattern` in shared) filling its box edge to edge. */
@Composable
fun CoverArt(cells: List<List<Long?>>, modifier: Modifier = Modifier, alpha: Float = 1f, empty: Color = SurfaceVariantDark) {
    val palette = AppPalette.current
    val inks = remember(cells, palette) {
        val used = cells.flatten().filterNotNull().distinct()
        used.zip(ThemePalettes.pictureInks(used, palette)).toMap()
    }
    Canvas(modifier) {
        val rows = cells.size
        val cols = cells.firstOrNull()?.size ?: return@Canvas
        val w = size.width / cols
        val h = size.height / rows
        val gap = minOf(w, h) * 0.08f
        cells.forEachIndexed { r, row ->
            row.forEachIndexed { c, argb ->
                drawRoundRect(
                    color = inks[argb]?.let { Color(it).copy(alpha = alpha) } ?: empty,
                    topLeft = Offset(c * w + gap / 2, r * h + gap / 2),
                    size = Size(w - gap, h - gap),
                    cornerRadius = CornerRadius(minOf(w, h) * 0.14f),
                )
            }
        }
    }
}
