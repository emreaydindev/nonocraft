package com.neilb.nonocraft.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

@Composable
fun NonogramTheme(
    content: @Composable () -> Unit
) {
    val palette = AppPalette.current
    val scheme = remember(palette) {
        val base = if (palette.isDark) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = NeonCyan,
            onPrimary = OnNeon,
            secondary = PurpleAccent,
            tertiary = GameGold,
            background = BackgroundDark,
            surface = SurfaceDark,
            surfaceVariant = SurfaceVariantDark,
            surfaceContainer = SurfaceDark,
            surfaceContainerHigh = SurfaceVariantDark,
            surfaceContainerHighest = SurfaceVariantDark,
            error = DangerRed,
            onBackground = TextPrimary,
            onSurface = TextPrimary,
            onSurfaceVariant = TextSecondary,
            outline = BorderDark,
            outlineVariant = TextMuted,
            scrim = Color.Black,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography,
        content = content
    )
}
