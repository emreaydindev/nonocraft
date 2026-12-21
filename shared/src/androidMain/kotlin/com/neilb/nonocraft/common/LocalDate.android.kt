package com.neilb.nonocraft.common

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val isoDate = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

actual fun localDateIso(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate().format(isoDate)

actual fun utcOffsetMinutes(epochMillis: Long): Int =
    ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(epochMillis)).totalSeconds / 60

/**
 * MainActivity keeps [appLanguageOverride] in step with the per-app language: AppCompat's choice doesn't reach
 * [Locale.getDefault] before Android 13.
 */
@Volatile
var appLanguageOverride: String? = null

actual fun appLanguageTag(): String = appLanguageOverride ?: Locale.getDefault().toLanguageTag()
