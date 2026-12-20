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
}

@StringRes
fun AppIconStyle.titleRes(): Int = when (this) {
    AppIconStyle.CLASSIC -> R.string.icon_classic
    AppIconStyle.NIGHT -> R.string.icon_dark
    AppIconStyle.NEON_CUBE -> R.string.icon_neon
    AppIconStyle.EIGHT_BIT -> R.string.icon_pixel
    AppIconStyle.SYNTHWAVE -> R.string.icon_synth
    AppIconStyle.GOLD_CROWN -> R.string.icon_gold
}
