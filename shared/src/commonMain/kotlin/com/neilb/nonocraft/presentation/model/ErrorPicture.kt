package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.common.ErrorCode

/**
 * What an error page shows for a code: a small nonogram picture and which words go with it (the platforms
 * have the text). [art] rows are 11 cells: `1` in the text colour, `2` in the accent, anything else empty.
 */
enum class ErrorPicture(val art: List<String>, val canRetry: Boolean = true) {
    /** No connection: a Wi-Fi sign with a cross. */
    OFFLINE(
        listOf(
            "...........",
            "...11111...",
            ".111...111.",
            "11.......11",
            "...11111...",
            "..11...11..",
            "...........",
            "....2.2....",
            ".....2.....",
            "....2.2....",
            "...........",
        ),
    ),

    /** Our side failed: a face with crossed eyes. */
    SERVER(
        listOf(
            "..1111111..",
            ".1.......1.",
            "1.........1",
            "1.2.2.2.2.1",
            "1..2...2..1",
            "1.2.2.2.2.1",
            "1.........1",
            "1...111...1",
            "1..1...1..1",
            ".1.......1.",
            "..1111111..",
        ),
    ),

    /** The thing is gone: a question mark. */
    MISSING(
        listOf(
            "...........",
            "...11111...",
            "..11...11..",
            ".......11..",
            "......11...",
            ".....11....",
            ".....11....",
            "...........",
            ".....22....",
            ".....22....",
            "...........",
        ),
        canRetry = false,
    ),

    /** Not open for this player yet: a padlock. */
    LOCKED(
        listOf(
            "...11111...",
            "..1.....1..",
            "..1.....1..",
            "..1.....1..",
            ".222222222.",
            ".222222222.",
            ".2222.2222.",
            ".2222.2222.",
            ".222222222.",
            ".222222222.",
            "...........",
        ),
        canRetry = false,
    );

    companion object {
        fun of(code: ErrorCode): ErrorPicture = when (code) {
            ErrorCode.NETWORK -> OFFLINE
            ErrorCode.NOT_FOUND, ErrorCode.PUZZLE_NOT_FOUND -> MISSING
            ErrorCode.PREMIUM_REQUIRED, ErrorCode.DAILY_NOT_RELEASED, ErrorCode.LEVEL_LOCKED, ErrorCode.FORBIDDEN -> LOCKED
            else -> SERVER
        }
    }
}
