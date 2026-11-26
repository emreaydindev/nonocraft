package com.neilb.nonocraft.common

import kotlin.test.Test
import kotlin.test.assertEquals

class LocalDatesTest {
    @Test
    fun epochDaysRoundTrip() {
        assertEquals(0L, LocalDates.toEpochDay("1970-01-01"))
        assertEquals(20_418L, LocalDates.toEpochDay("2025-11-26"))
        for (day in listOf(-1L, 59L, 11_016L, 20_783L, 36_524L)) {
            assertEquals(day, LocalDates.toEpochDay(LocalDates.fromEpochDay(day)))
        }
    }

    @Test
    fun plusDaysCrossesMonthsYearsAndLeapDays() {
        assertEquals("2026-11-20", LocalDates.plusDays("2026-11-26", -6))
        assertEquals("2026-12-31", LocalDates.plusDays("2027-01-01", -1))
        assertEquals("2028-02-29", LocalDates.plusDays("2028-02-28", 1))
        assertEquals("2027-03-01", LocalDates.plusDays("2027-02-28", 1))
        assertEquals("2026-08-27", LocalDates.plusDays("2026-11-26", -91))
    }
}
