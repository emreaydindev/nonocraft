package com.neilb.nonocraft.presentation.theme

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.ThemePalettes

/**
 * The neon cube in the theme's colour; on a light theme the Prototype cube, since the neon one is made to glow on
 * dark (`icons/generate_icons.swift` draws it in the Light theme's colours). It never follows the launcher icon.
 * Decorative: the name is read next to it.
 */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    val palette = AppPalette.current
    if (!palette.isDark) {
        Image(painterResource(R.drawable.ic_light_cube_logo), contentDescription = null, modifier = modifier)
        return
    }
    val filter = remember(palette) {
        ThemePalettes.logoMatrix(palette)?.let { m ->
            val values = FloatArray(20)
            for (row in 0..2) for (column in 0..2) values[row * 5 + column] = m[row * 3 + column]
            values[18] = 1f // alpha stays
            ColorFilter.colorMatrix(ColorMatrix(values))
        }
    }
    Image(painterResource(R.drawable.ic_neon_cube_logo), contentDescription = null, modifier = modifier, colorFilter = filter)
}
