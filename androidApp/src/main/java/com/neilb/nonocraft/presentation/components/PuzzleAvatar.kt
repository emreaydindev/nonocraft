package com.neilb.nonocraft.presentation.components

import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.shape.RoundedCornerShape
import android.graphics.Bitmap
import com.neilb.nonocraft.domain.model.ThemePalettes
import com.neilb.nonocraft.presentation.theme.AppPalette
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.presentation.text.uppercaseForDisplay
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark

/**
 * A player's avatar: their chosen puzzle drawn as pixels inside a circle, or the first letter of [name]
 * while it loads or when they have none. Decorative for accessibility (the name is read next to it).
 */
@Composable
fun PuzzleAvatar(
    avatar: Avatar?,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    accent: Color = NeonCyan,
) {
    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { }
            .clip(CircleShape)
            .background(avatar?.background?.let { Color(it) } ?: SurfaceVariantDark)
            .border((size.value / 40f).coerceAtLeast(1f).dp, accent.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (avatar != null && avatar.cells.isNotEmpty()) {
            // A full picture fills the circle; a lone subject is inset so its corners stay inside.
            PixelArt(avatar, Modifier.fillMaxSize().padding(if (avatar.coversCircle) 0.dp else size * 0.15f))
        } else {
            Text(
                text = name.take(1).uppercaseForDisplay(),
                color = accent,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont,
            )
        }
    }
}

/** The picture's colours in the current theme; on its own background it keeps them in every theme. */
@Composable
private fun shownInks(art: Avatar): List<Long> {
    val palette = AppPalette.current
    return remember(art, palette) { if (art.background != null) art.colors else ThemePalettes.pictureInks(art.colors, palette) }
}

/** One pixel per cell: scaled up without smoothing, so there is never a line between cells. Empty cells are [empty] or see-through. */
private fun Avatar.toImage(inks: List<Long>, empty: Int = 0): ImageBitmap {
    val rows = cells.size
    val cols = cells.maxOf { it.size }.coerceAtLeast(1)
    val pixels = IntArray(rows * cols)
    cells.forEachIndexed { r, row ->
        row.forEachIndexed { c, value ->
            val argb = if (value > 0) inks.getOrElse(value - 1) { inks.first() } else background
            pixels[r * cols + c] = argb?.toInt() ?: empty
        }
    }
    return Bitmap.createBitmap(pixels, cols, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun DrawScope.drawPicture(image: ImageBitmap, inset: Float) {
    val cell = minOf((size.width - 2 * inset) / image.width, (size.height - 2 * inset) / image.height)
    val drawn = IntSize((cell * image.width).roundToInt(), (cell * image.height).roundToInt())
    val origin = IntOffset(((size.width - drawn.width) / 2).roundToInt(), ((size.height - drawn.height) / 2).roundToInt())
    drawImage(image, dstOffset = origin, dstSize = drawn, filterQuality = FilterQuality.None)
}

/** A solved picture drawn as pixels, centred in the space it gets. */
@Composable
fun PixelArt(art: Avatar, modifier: Modifier = Modifier) {
    val inks = shownInks(art)
    val image = remember(art, inks) { art.toImage(inks) }
    Canvas(modifier) { drawPicture(image, inset = 0f) }
}

/** A finished picture as a card: smooth, with a margin in its background's colour; one that fills its board gets soft corners. */
@Composable
fun FramedPicture(art: Avatar, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    val inks = shownInks(art)
    val plain = SurfaceVariantDark
    val frame = remember(art, inks) { art.frameColor(inks) }?.let { Color(it) } ?: plain
    // Holes in a picture that fills its board keep the plain colour, not the frame's. They are part of the image:
    // a layer under it would show as a thin line along the soft corners.
    val image = remember(art, inks, plain) { art.toImage(inks, empty = plain.toArgb()) }
    Canvas(modifier.clip(shape).background(frame)) {
        val inset = size.minDimension * PICTURE_MARGIN
        val side = size.minDimension - 2 * inset
        val inner = Rect(Offset((size.width - side) / 2, (size.height - side) / 2), Size(side, side))
        // A lone subject keeps its shape: only a full picture has corners to soften.
        val corner = if (art.background == null && art.coversCircle) side * PICTURE_CORNER else 0f
        clipPath(Path().apply { addRoundRect(RoundRect(inner, CornerRadius(corner))) }) {
            drawPicture(image, inset)
        }
    }
}

/** Margin around a framed picture and the roundness of its own corners, as shares of its side. */
const val PICTURE_MARGIN = 0.1f
private const val PICTURE_CORNER = 0.05f
