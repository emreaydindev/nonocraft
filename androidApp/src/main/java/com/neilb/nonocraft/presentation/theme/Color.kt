package com.neilb.nonocraft.presentation.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.neilb.nonocraft.domain.model.ThemePalette
import com.neilb.nonocraft.domain.model.ThemePalettes

/**
 * The theme in effect (shared [ThemePalettes], S23). Snapshot state, so every composition and draw
 * block that reads a colour below updates when MainActivity switches the theme. The names keep their
 * dark-theme origin; they mean "background", "primary accent" and so on in every theme.
 */
object AppPalette {
    var current: ThemePalette by mutableStateOf(ThemePalettes.dark)
}

val BackgroundDark: Color get() = Color(AppPalette.current.background)
val SurfaceDark: Color get() = Color(AppPalette.current.surface)
val SurfaceVariantDark: Color get() = Color(AppPalette.current.surfaceVariant)
val BorderDark: Color get() = Color(AppPalette.current.border)

val NeonCyan: Color get() = Color(AppPalette.current.primary)
/** Text and icons on a [NeonCyan] fill. */
val OnNeon: Color get() = Color(AppPalette.current.onPrimary)
val PurpleAccent: Color get() = Color(AppPalette.current.accent)
val GameGold: Color get() = Color(AppPalette.current.gold)
val DangerRed: Color get() = Color(AppPalette.current.danger)
val BrightGreen: Color get() = Color(AppPalette.current.success)

// Secondary and muted text meet 4.5:1 on every surface in every theme (AppearanceTest).
val TextPrimary: Color get() = Color(AppPalette.current.textPrimary)
val TextSecondary: Color get() = Color(AppPalette.current.textSecondary)
val TextMuted: Color get() = Color(AppPalette.current.textMuted)

/** True for every theme but Light (and System on a light device). */
val IsDarkTheme: Boolean get() = AppPalette.current.isDark

/** Text and icons on a [PurpleAccent] fill (Retro Wave's accent is a light cyan). */
val OnAccent: Color get() = if (Color(AppPalette.current.accent).luminance() > 0.4f) Color(0xFF0A0A0F) else Color.White
