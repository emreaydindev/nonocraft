package com.neilb.nonocraft.presentation.screens.settings.subscreens

import androidx.annotation.StringRes
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.domain.model.AppTheme

@StringRes
fun AppTheme.titleRes(): Int = when (this) {
    AppTheme.SYSTEM -> R.string.theme_system
    AppTheme.DARK -> R.string.theme_dark
    AppTheme.LIGHT -> R.string.theme_light
    AppTheme.AMOLED -> R.string.theme_amoled
    AppTheme.CYBERPUNK -> R.string.theme_cyberpunk
    AppTheme.RETRO_WAVE -> R.string.theme_retro
    AppTheme.GOLD -> R.string.theme_gold
}

@StringRes
fun AppIconStyle.titleRes(): Int = when (this) {
    AppIconStyle.CLASSIC -> R.string.icon_classic
    AppIconStyle.CLUE_GRID -> R.string.icon_clue_grid
    AppIconStyle.PAPER -> R.string.icon_paper
    AppIconStyle.PROTOTYPE -> R.string.icon_prototype
    AppIconStyle.SYNTHWAVE -> R.string.icon_synth
    AppIconStyle.GOLD_NEON -> R.string.icon_gold_neon
}
