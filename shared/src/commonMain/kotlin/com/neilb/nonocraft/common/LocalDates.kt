package com.neilb.nonocraft.common

/** Calendar arithmetic on `yyyy-MM-dd` strings (proleptic Gregorian), without a date library. */
object LocalDates {
    /** [date] moved by [days] (negative goes back). */
    fun plusDays(date: String, days: Int): String = fromEpochDay(toEpochDay(date) + days)

    /** 1 = Monday … 7 = Sunday. */
    fun dayOfWeek(date: String): Int = (((toEpochDay(date) + 3) % 7 + 7) % 7).toInt() + 1

    /** `yyyy-MM-dd` of a day in a month (1-based). */
    fun of(year: Int, month: Int, day: Int): String =
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    fun daysInMonth(year: Int, month: Int): Int {
        val next = if (month == 12) of(year + 1, 1, 1) else of(year, month + 1, 1)
        return (toEpochDay(next) - toEpochDay(of(year, month, 1))).toInt()
    }

    fun toEpochDay(date: String): Long {
        val (y, m, d) = date.split('-').map { it.toInt() }
        val year = if (m <= 2) y - 1 else y
        val era = (if (year >= 0) year else year - 399) / 400
        val yoe = year - era * 400
        val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146_097L + doe - 719_468L
    }

    fun fromEpochDay(epochDay: Long): String {
        val z = epochDay + 719_468L
        val era = (if (z >= 0) z else z - 146_096L) / 146_097L
        val doe = z - era * 146_097L
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val y = yoe + era * 400 + if (m <= 2) 1 else 0
        return "${y.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }
}
