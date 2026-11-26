package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** One row of `GET /daily/days`: a day's daily and whether the caller solved it. */
@Serializable
data class DailyDayDto(
    val date: String,
    val id: String,
    val title: String = "",
    val size: Int = 0,
    val difficulty: String? = null,
    val isCompleted: Boolean = false,
    val isToday: Boolean = false,
)
