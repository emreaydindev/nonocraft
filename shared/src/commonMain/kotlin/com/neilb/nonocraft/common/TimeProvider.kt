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

/** The app's display language as a BCP 47 tag (`tr`, `en-GB`): the server picks e-mail and push copy by it (D§14). */
expect fun appLanguageTag(): String

/** Minutes east of UTC of the device's time zone at [epochMillis] (push reminders, D§7). */
expect fun utcOffsetMinutes(epochMillis: Long): Int

/** `yyyy-MM-dd` of [epochMillis] in the device's time zone, always with ASCII digits. */
expect fun localDateIso(epochMillis: Long): String
