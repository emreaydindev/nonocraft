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
