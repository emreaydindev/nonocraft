package com.neilb.nonocraft.common

import kotlin.time.Clock

/** Wall clock in epoch millis; tests swap it to move time (crystal refill countdown). */
fun interface TimeProvider {
    fun nowMillis(): Long

    /** The device's local calendar date, `yyyy-MM-dd` (daily puzzle and streak day). */
    fun localDate(): String = localDateIso(nowMillis())

    companion object {
        val System = TimeProvider { Clock.System.now().toEpochMilliseconds() }
    }
}

/** `yyyy-MM-dd` of [epochMillis] in the device's time zone, always with ASCII digits. */
expect fun localDateIso(epochMillis: Long): String
