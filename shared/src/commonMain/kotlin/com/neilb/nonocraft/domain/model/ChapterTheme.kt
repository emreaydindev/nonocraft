package com.neilb.nonocraft.domain.model

/**
 * The look of a campaign chapter (D§8): every one has a title, an icon and its own colour on the map.
 * [id] picks the title string (`chapter_<id>`) and the icon on each platform.
 */
enum class ChapterTheme(val id: String, private val onDark: Long, private val onLight: Long) {
    FIRST_PIXELS("first_pixels", 0xFF00FFDC, 0xFF006B5D),
    NEON_GARDEN("neon_garden", 0xFF5CF27A, 0xFF1A6B2D),
    DEEP_SEA("deep_sea", 0xFF3FA9FF, 0xFF125AA6),
    DESERT_SUN("desert_sun", 0xFFFFB340, 0xFF854E00),
    FROZEN_PEAKS("frozen_peaks", 0xFF9BE8FF, 0xFF115F76),
    NIGHT_CITY("night_city", 0xFFFF6FD0, 0xFFA01A77),
    LOST_JUNGLE("lost_jungle", 0xFFB5E550, 0xFF4B6308),
    CLOCKWORK("clockwork", 0xFFFF8A5C, 0xFF9F3B16),
    OUTER_SPACE("outer_space", 0xFFB79CFF, 0xFF6239B8),
    GRAND_GALLERY("grand_gallery", 0xFFFFD700, 0xFF785500);

    /** ARGB, readable on that kind of theme (tested). */
    fun accent(isDark: Boolean): Long = if (isDark) onDark else onLight

    companion object {
        /** Chapter numbers start at 1; more chapters than themes start over. */
        fun of(chapter: Int): ChapterTheme = entries[(chapter - 1).coerceAtLeast(0) % entries.size]
    }
}
