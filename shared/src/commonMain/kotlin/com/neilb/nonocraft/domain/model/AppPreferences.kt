package com.neilb.nonocraft.domain.model

/**
 * The player's on-device settings (Settings › Appearance and Game). Defaults follow DECISIONS §2 and §17:
 * wrong-move warning and sound effects on, music off.
 */
data class AppPreferences(
    val neonEffects: Boolean = true,
    val vibration: Boolean = true,
    val soundEffects: Boolean = true,
    /** The ambient loop (D§17), off by default; pauses whenever the app is in the background. */
    val music: Boolean = false,
    /** Classic / Colored: a wrong cell flashes red. Mistakes still cost hearts when it's off. */
    val wrongMoveWarning: Boolean = true,
    /** Saved choice; [Appearance] falls back to the free default while a Pro theme is locked. */
    val theme: AppTheme = AppTheme.DEFAULT,
    val appIcon: AppIconStyle = AppIconStyle.DEFAULT,
    /** The pinch-to-zoom animation was shown on the first big board. */
    val zoomHintSeen: Boolean = false,
)

/** The account's push switches, kept on the server (`/notifications/preferences`). */
data class NotificationPreferences(
    val dailyReminder: Boolean = true,
    val newFollowers: Boolean = true,
    val likesAndComments: Boolean = true,
    /** Opt-in. */
    val announcements: Boolean = false,
)
