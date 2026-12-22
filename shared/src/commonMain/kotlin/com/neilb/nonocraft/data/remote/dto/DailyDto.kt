package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** One row of `GET /daily/days`: a day's daily and whether the caller solved it. */
@Serializable
data class DailyDayDto(
    val date: String,
    val id: String,
    val title: String = "",
    val titleTr: String? = null,
    val size: Int = 0,
    val difficulty: String? = null,
    val isCompleted: Boolean = false,
    val isToday: Boolean = false,
    /** Only on days the caller solved. */
    @Serializable(with = GridSerializer::class) val grid: List<List<Int>> = emptyList(),
    @Serializable(with = PaletteHexSerializer::class) val paletteHex: List<String> = emptyList(),
)

/** `GET /daily/archive`: the first day that has a daily (null when none has). */
@Serializable
data class DailyArchiveDto(val firstDate: String? = null)
