package com.neilb.nonocraft.domain.model

import kotlin.math.sqrt
import kotlin.math.pow
/** App themes (Settings › App Theme). Cyberpunk, Retro Wave and Gold are Pro (D§3 perk 11). */
enum class AppTheme(val id: String, val isPro: Boolean) {
    SYSTEM("system", false),
    DARK("dark", false),
    LIGHT("light", false),
    AMOLED("amoled", false),
    CYBERPUNK("cyberpunk", true),
    RETRO_WAVE("retro_wave", true),
    GOLD("gold", true);

    companion object {
        val DEFAULT = SYSTEM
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

    /** The icon to offer along with [theme] when the player picks it (see [MATCHES]). Null: just switch. */
    fun matchingIcon(theme: AppTheme): AppIconStyle? = MATCHES[theme].takeIf { theme != this.theme && it != icon && !isLocked(theme) }

    /** The theme to offer along with [icon], the other way round. */
    fun matchingTheme(icon: AppIconStyle): AppTheme? =
        MATCHES.entries.firstOrNull { it.value == icon }?.key?.takeIf { icon != this.icon && it != theme && !isLocked(icon) }

    private companion object {
        /** Themes and icons drawn in the same colours. */
        val MATCHES = mapOf(AppTheme.GOLD to AppIconStyle.GOLD_NEON, AppTheme.LIGHT to AppIconStyle.PROTOTYPE)
    }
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

    /** The logo's cyan and ink on a cyan-tinted white; the primary is that cyan, dark enough to read. */
    val light = ThemePalette(
        isDark = false,
        background = 0xFFEDF7F9, surface = 0xFFFFFFFF, surfaceVariant = 0xFFE0EFF3, border = 0xFFB9D3DA,
        primary = 0xFF007A8A, onPrimary = 0xFFFFFFFF, accent = 0xFF8A2BC2, gold = 0xFFA87400,
        danger = 0xFFC62828, success = 0xFF2E7D32,
        textPrimary = 0xFF1A1C24, textSecondary = 0xFF43525A, textMuted = 0xFF4F6068,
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

    /** Goes with the Gold Neon icon. */
    val gold = ThemePalette(
        isDark = true,
        background = 0xFF14100A, surface = 0xFF1E1810, surfaceVariant = 0xFF2A2216, border = 0xFF4A3C22,
        primary = 0xFFFFC83D, onPrimary = 0xFF1A1206, accent = 0xFFFF9F43, gold = 0xFFFFD700,
        danger = 0xFFFF5C5C, success = 0xFF7ED957,
        textPrimary = 0xFFFFF8E7, textSecondary = 0xFFCFC0A0, textMuted = 0xFFB3A585,
    )

    /** [systemIsDark] only matters for [AppTheme.SYSTEM]. */
    fun of(theme: AppTheme, systemIsDark: Boolean): ThemePalette = when (theme) {
        AppTheme.SYSTEM -> if (systemIsDark) dark else light
        AppTheme.DARK -> dark
        AppTheme.LIGHT -> light
        AppTheme.AMOLED -> amoled
        AppTheme.CYBERPUNK -> cyberpunk
        AppTheme.RETRO_WAVE -> retroWave
        AppTheme.GOLD -> gold
    }

    /**
     * Recolours the logo inside the app (the cyan neon cube) with the theme's primary colour: three rows
     * (red, green, blue out) of three factors (red, green, blue in). The cube is cyan on near-black, so green minus
     * red says how much of a pixel is neon. Null where the logo keeps its own cyan.
     */
    fun logoMatrix(palette: ThemePalette): List<Float>? {
        if (palette.primary == dark.primary) return null
        return listOf(16, 8, 0).flatMap { shift ->
            val c = ((palette.primary shr shift) and 0xFF) / 255f
            listOf(1 - c, c, 0f)
        }
    }

    /**
     * A puzzle colour as a board on [surface] shows it. On a light theme, a colour that nearly
     * disappears on the surface (a mono puzzle's white ink) is drawn in the text colour instead, so the
     * cells and their clues stay readable. On a dark theme a dark colour is lightened just enough to stand
     * out: navy becomes a clear blue and black a light grey (not white, which may be another colour).
     */
    fun boardInk(argb: Long, palette: ThemePalette, surface: Long = palette.surface): Long =
        when {
            contrast(argb or 0xFF000000, surface) >= (if (palette.isDark) MIN_INK_CONTRAST_DARK else MIN_INK_CONTRAST) -> argb
            palette.isDark -> lighten(argb or 0xFF000000, surface)
            else -> palette.textPrimary
        }

    /** The colours of a finished picture (cards, thumbnails, avatars), colour 1 first. See [drawingInks]. */
    fun pictureInks(argbs: List<Long>, palette: ThemePalette): List<Long> = drawingInks(argbs, palette, MIN_INK_CONTRAST)

    /**
     * The colours of a board being played; darker on Light than in a picture, the clue numbers use them too.
     * A puzzle in one black, white or grey ink is played in the theme's own colour: the ink belongs to the finished
     * picture (dark slate on a pale background) and would only be a dull grey on the board.
     */
    fun gameInks(argbs: List<Long>, palette: ThemePalette): List<Long> {
        val lone = argbs.distinct().singleOrNull()
        return if (lone != null && isNeutral(lone)) argbs.map { palette.primary } else drawingInks(argbs, palette, MIN_CLUE_CONTRAST_LIGHT)
    }

    private fun isNeutral(argb: Long): Boolean = listOf(16, 8, 0).map { (argb shr it) and 0xFF }.let { it.max() - it.min() <= 40 }

    /**
     * [boardInk] for a whole drawing. With several colours on a light theme a pale one keeps its hue and is
     * only darkened to [target] (white becomes a light grey, yellow stays yellow), a bit more when it would
     * look like another colour of the drawing. A lone pale colour still turns into the text colour.
     */
    private fun drawingInks(argbs: List<Long>, palette: ThemePalette, target: Double): List<Long> {
        if (palette.isDark || argbs.distinct().size < 2) return argbs.map { boardInk(it, palette) }
        val (pale, clear) = argbs.distinct().partition { contrast(it or 0xFF000000, palette.surface) < MIN_INK_CONTRAST }
        val shown = clear.associateWith { it }.toMutableMap()
        for (ink in pale.sortedByDescending { contrast(it or 0xFF000000, 0xFF000000) }) {
            shown[ink] = (0..30).map { darken(ink, it / 50.0) }.firstOrNull { c ->
                contrast(c, palette.surface) >= target && shown.values.all { distance(it, c) >= MIN_INK_DISTANCE }
            } ?: darken(ink, 0.6)
        }
        return argbs.map { shown.getValue(it) }
    }

    private fun darken(argb: Long, share: Double): Long {
        fun channel(shift: Int): Long = (((argb shr shift) and 0xFF) * (1 - share)).toLong() shl shift
        return 0xFF000000 or channel(16) or channel(8) or channel(0)
    }

    private fun distance(a: Long, b: Long): Double =
        sqrt(listOf(16, 8, 0).sumOf { s -> (((a shr s) and 0xFF) - ((b shr s) and 0xFF)).toDouble().pow(2) })

    private const val MIN_CLUE_CONTRAST_LIGHT = 2.2

    /** Two colours of one drawing closer than this (in RGB) are hard to tell apart. */
    private const val MIN_INK_DISTANCE = 40.0

    /** Below this a colour can't be told from what it is drawn on. */
    const val MIN_INK_CONTRAST = 1.6

    /** Clue numbers and the Fill button use puzzle colours too, so dark themes ask for more. */
    const val MIN_INK_CONTRAST_DARK = 3.2

    private fun lighten(argb: Long, surface: Long): Long {
        var out = argb
        for (step in 1..20) {
            out = mixWithWhite(argb, step / 20.0)
            if (contrast(out, surface) >= MIN_INK_CONTRAST_DARK) break
        }
        return out
    }

    private fun mixWithWhite(argb: Long, share: Double): Long {
        fun channel(shift: Int): Long {
            val c = (argb shr shift) and 0xFF
            return (c + (255 - c) * share).toLong().coerceIn(0, 255) shl shift
        }
        return 0xFF000000 or channel(16) or channel(8) or channel(0)
    }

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
