package com.neilb.nonocraft.domain.model

/** App themes (Settings › App Theme). Cyberpunk and Retro Wave are Pro (D§3 perk 11). */
enum class AppTheme(val id: String, val isPro: Boolean) {
    SYSTEM("system", false),
    DARK("dark", false),
    LIGHT("light", false),
    AMOLED("amoled", false),
    CYBERPUNK("cyberpunk", true),
    RETRO_WAVE("retro_wave", true);

    companion object {
        val DEFAULT = DARK
        fun fromId(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Launcher icons (Settings › App Icon). Each platform maps [id] to its own asset: an Android
 * `activity-alias` and an iOS alternate icon. Free: Classic (the neon cube logo), Clue Grid and Paper
 * (the clue-grid logo prototype, cyan on dark and black on white), Prototype (the first purple cube).
 * Pro: Synthwave and Gold Neon. Ids that are gone (night, eight_bit, gold_crown, neon_cube) fall back
 * to Classic through [fromId].
 */
enum class AppIconStyle(val id: String, val isPro: Boolean) {
    CLASSIC("classic", false),
    CLUE_GRID("clue_grid", false),
    PAPER("paper", false),
    PROTOTYPE("prototype", false),
    SYNTHWAVE("synthwave", true),
    GOLD_NEON("gold_neon", true);

    companion object {
        val DEFAULT = CLASSIC
        fun fromId(id: String?): AppIconStyle = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * What the app shows now: the chosen theme and icon, or the free defaults while a Pro choice is
 * locked (Pro ended, or another account signed in). The choice itself stays saved, so it comes back
 * with Pro.
 */
data class Appearance(
    val selectedTheme: AppTheme = AppTheme.DEFAULT,
    val selectedIcon: AppIconStyle = AppIconStyle.DEFAULT,
    val isPro: Boolean = false,
    /** Until Pro is known after launch, a saved Pro choice stays in effect (no icon flip at launch). */
    val isProKnown: Boolean = true,
) {
    private val fallBack: Boolean get() = isProKnown && !isPro
    val theme: AppTheme get() = if (selectedTheme.isPro && fallBack) AppTheme.DEFAULT else selectedTheme
    val icon: AppIconStyle get() = if (selectedIcon.isPro && fallBack) AppIconStyle.DEFAULT else selectedIcon

    fun isLocked(theme: AppTheme) = theme.isPro && !isPro
    fun isLocked(icon: AppIconStyle) = icon.isPro && !isPro
}

/**
 * One theme's colour tokens as ARGB. Both platforms read every surface, text and accent colour from
 * here. Contrast rules (tested): primary text ≥ 7:1 and secondary / muted text ≥ 4.5:1 on the
 * background and both surfaces; [onPrimary] ≥ 4.5:1 on [primary].
 */
data class ThemePalette(
    val isDark: Boolean,
    val background: Long,
    val surface: Long,
    val surfaceVariant: Long,
    val border: Long,
    /** The neon accent (buttons, selection, progress). */
    val primary: Long,
    /** Text and icons on [primary]. */
    val onPrimary: Long,
    val accent: Long,
    /** Stars and Pro. */
    val gold: Long,
    val danger: Long,
    val success: Long,
    val textPrimary: Long,
    val textSecondary: Long,
    val textMuted: Long,
)

object ThemePalettes {
    val dark = ThemePalette(
        isDark = true,
        background = 0xFF121212, surface = 0xFF1C1C1E, surfaceVariant = 0xFF242426, border = 0xFF2A2A2C,
        primary = 0xFF00FFDC, onPrimary = 0xFF0A0A0F, accent = 0xFFB64FF6, gold = 0xFFFFD700,
        danger = 0xFFE24B4A, success = 0xFF3BE813,
        textPrimary = 0xFFF5F5F5, textSecondary = 0xFFA0A0A0, textMuted = 0xFF8E8E8E,
    )

    val amoled = dark.copy(
        background = 0xFF000000, surface = 0xFF0E0E10, surfaceVariant = 0xFF18181A, border = 0xFF26262A,
    )

    val light = ThemePalette(
        isDark = false,
        background = 0xFFF4F5F7, surface = 0xFFFFFFFF, surfaceVariant = 0xFFEBEDF0, border = 0xFFD3D7DE,
        primary = 0xFF00806F, onPrimary = 0xFFFFFFFF, accent = 0xFF8A2BC2, gold = 0xFFA87400,
        danger = 0xFFC62828, success = 0xFF2E7D32,
        textPrimary = 0xFF15171C, textSecondary = 0xFF4F545C, textMuted = 0xFF5C616A,
    )

    val cyberpunk = ThemePalette(
        isDark = true,
        background = 0xFF0D0221, surface = 0xFF180A30, surfaceVariant = 0xFF22113F, border = 0xFF3A1F5C,
        primary = 0xFFFCEE0A, onPrimary = 0xFF0D0221, accent = 0xFFFF2A6D, gold = 0xFFFFC300,
        danger = 0xFFFF3864, success = 0xFF00F5A0,
        textPrimary = 0xFFF5F0FF, textSecondary = 0xFFBCAEDC, textMuted = 0xFFA898CB,
    )

    val retroWave = ThemePalette(
        isDark = true,
        background = 0xFF1A1033, surface = 0xFF241845, surfaceVariant = 0xFF2D1F52, border = 0xFF45306E,
        primary = 0xFFFF71CE, onPrimary = 0xFF1A1033, accent = 0xFF01CDFE, gold = 0xFFFFFB96,
        danger = 0xFFFF5370, success = 0xFF05FFA1,
        textPrimary = 0xFFFFF5FC, textSecondary = 0xFFCDBBE6, textMuted = 0xFFB9A5D9,
    )

    /** [systemIsDark] only matters for [AppTheme.SYSTEM]. */
    fun of(theme: AppTheme, systemIsDark: Boolean): ThemePalette = when (theme) {
        AppTheme.SYSTEM -> if (systemIsDark) dark else light
        AppTheme.DARK -> dark
        AppTheme.LIGHT -> light
        AppTheme.AMOLED -> amoled
        AppTheme.CYBERPUNK -> cyberpunk
        AppTheme.RETRO_WAVE -> retroWave
    }

    /**
     * A puzzle colour as a board on [surface] shows it. On a light theme, a colour that nearly
     * disappears on the surface (a mono puzzle's white ink) is drawn in the text colour instead, so the
     * cells and their clues stay readable. On a dark theme a near-black colour of a multi-colour puzzle
     * is drawn grey (not white, which may be another of its colours).
     */
    fun boardInk(argb: Long, palette: ThemePalette, surface: Long = palette.surface): Long =
        when {
            contrast(argb or 0xFF000000, surface) >= MIN_INK_CONTRAST -> argb
            palette.isDark -> palette.textMuted
            else -> palette.textPrimary
        }

    /** Below this a colour can't be told from what it is drawn on. */
    const val MIN_INK_CONTRAST = 1.6

    /** WCAG contrast ratio of two opaque ARGB colours. */
    fun contrast(a: Long, b: Long): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF).toDouble() / 255.0
            return if (c <= 0.03928) c / 12.92 else kotlin.math.exp(2.4 * kotlin.math.ln((c + 0.055) / 1.055))
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
