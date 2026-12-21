package com.neilb.nonocraft.presentation.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.AppIconStyle

/** The launcher icon in effect; the logo inside the app matches it. */
val LocalAppIcon = staticCompositionLocalOf { AppIconStyle.DEFAULT }

@DrawableRes
fun AppIconStyle.logoRes(): Int = when (this) {
    AppIconStyle.CLASSIC -> R.drawable.ic_neon_cube_logo
    AppIconStyle.CLUE_GRID -> R.drawable.logo_clue_grid
    AppIconStyle.PAPER -> R.drawable.logo_paper
    AppIconStyle.PROTOTYPE -> R.drawable.logo_prototype
    AppIconStyle.SYNTHWAVE -> R.drawable.logo_synthwave
    AppIconStyle.GOLD_NEON -> R.drawable.logo_gold_neon
}
