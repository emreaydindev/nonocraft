package com.neilb.nonocraft.domain.model

/**
 * The app's sound effects (D§17). [fileName] is the resource name on both platforms:
 * Android `res/raw/<fileName>.ogg`, iOS `Resources/Audio/<fileName>.caf`.
 */
enum class SoundEffect(val fileName: String) {
    FILL("sfx_fill"),
    CROSS("sfx_cross"),
    MISTAKE("sfx_mistake"),
    LINE_COMPLETE("sfx_line_complete"),
    PUZZLE_COMPLETE("sfx_puzzle_complete"),
    STAR("sfx_star"),
    HINT("sfx_hint"),
    TAP("sfx_tap"),
    REVIVE("sfx_revive"),
    CHAPTER_UNLOCK("sfx_chapter_unlock"),
}

/** The ambient loop's resource name (Android `.ogg`, iOS `.m4a`); plays only while the Music setting is on. */
const val AMBIENT_MUSIC_FILE = "music_ambient"
