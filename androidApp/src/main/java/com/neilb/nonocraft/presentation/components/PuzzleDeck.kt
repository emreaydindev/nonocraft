package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.neilb.nonocraft.domain.model.PlaylistCover
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark

/** The last puzzles of a playlist as a fanned deck of cards, the newest on top. */
@Composable
fun PuzzleDeck(covers: List<PlaylistCover>, tint: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = maxHeight * 0.76f
        // Drawn back to front: the newest card, first in the list, comes last.
        covers.indices.reversed().forEach { index ->
            val (shift, angle) = fan(index, covers.size)
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier
                    .offset(x = side * shift, y = side * 0.04f * index)
                    .rotate(angle)
                    .size(side)
                    .shadow(4.dp, shape)
                    .clip(shape)
                    .background(SurfaceVariantDark)
                    .border(1.5.dp, tint.copy(alpha = 0.6f), shape),
                contentAlignment = Alignment.Center,
            ) {
                val art = covers[index].art
                if (art != null) PixelArt(art, Modifier.fillMaxSize().padding(side * 0.07f))
                else Icon(Icons.Rounded.Extension, contentDescription = null, tint = tint, modifier = Modifier.size(side * 0.4f))
            }
        }
    }
}

/** Sideways shift (in card widths) and turn of the card at [index]; the top card stays straight. */
private fun fan(index: Int, count: Int): Pair<Float, Float> = when {
    count == 1 || index == 0 -> 0f to 0f
    index == 1 -> 0.34f to 9f
    else -> -0.34f to -9f
}
