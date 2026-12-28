package com.jigsawworld.app.domain

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyChallengeTest {

    @Test
    fun `epoch day round trips through iso date`() {
        for (day in listOf(-1_000L, 0L, 1L, 20_641L, 30_000L)) {
            val iso = DailyDates.isoDate(day)
            assertEquals(day, DailyDates.fromIso(iso))
        }
        assertEquals("1970-01-01", DailyDates.isoDate(0L))
        assertEquals("2026-12-28", DailyDates.isoDate(DailyDates.fromIso("2026-12-28")!!))
    }

    @Test
    fun `local date uses the time zone offset`() {
        val utcMidnight = 1_766_880_000_000L // 2025-12-28T00:00:00Z
        assertEquals("2025-12-28", DailyDates.isoDate(DailyDates.epochDayOf(utcMidnight, TimeZone.getTimeZone("UTC"))))
        val lateUtc = utcMidnight + 23 * 3_600_000L
        assertEquals(
            "2025-12-29",
            DailyDates.isoDate(DailyDates.epochDayOf(lateUtc, TimeZone.getTimeZone("GMT+02:00"))),
        )
    }

    @Test
    fun `days in month handles february leap years and rollover`() {
        assertEquals(31, DailyDates.daysInMonth(2027, 1))
        assertEquals(30, DailyDates.daysInMonth(2027, 4))
        assertEquals(28, DailyDates.daysInMonth(2027, 2))
        assertEquals(29, DailyDates.daysInMonth(2028, 2)) // leap year
        assertEquals(28, DailyDates.daysInMonth(2100, 2)) // century, not leap
        assertEquals(29, DailyDates.daysInMonth(2000, 2)) // 400-year leap
        // Month/year boundaries are consecutive epoch days.
        assertEquals(
            DailyDates.toEpochDay(2027, 1, 31) + 1,
            DailyDates.toEpochDay(2027, 2, 1),
        )
        assertEquals(
            DailyDates.toEpochDay(2026, 12, 31) + 1,
            DailyDates.toEpochDay(2027, 1, 1),
        )
        assertEquals(
            DailyDates.toEpochDay(2028, 2, 29) + 1,
            DailyDates.toEpochDay(2028, 3, 1),
        )
        // Invalid dates are rejected, not rolled over.
        assertEquals(null, DailyDates.fromIso("2027-02-29"))
        assertEquals(null, DailyDates.fromIso("2027-04-31"))
    }

    @Test
    fun `monthly set has one puzzle per date and only the current month`() {
        assertEquals(31, MonthlyDaily.specsForMonth(2027, 1).size)
        assertEquals(28, MonthlyDaily.specsForMonth(2027, 2).size)
        assertEquals(29, MonthlyDaily.specsForMonth(2028, 2).size)
        assertEquals(30, MonthlyDaily.specsForMonth(2027, 4).size)
        val january = MonthlyDaily.specsForMonth(2027, 1)
        assertEquals("2027-01-01", january.first().isoDate)
        assertEquals("2027-01-31", january.last().isoDate)
        // February's set is a different set: old month gone, new month fresh.
        val february = MonthlyDaily.specsForMonth(2027, 2)
        assertTrue(january.none { jan -> february.any { it.isoDate == jan.isoDate } })
        assertTrue(january.none { jan -> february.any { it.seed == jan.seed } })
    }

    @Test
    fun `daily seed is stable per date and unique across years`() {
        assertEquals(
            MonthlyDaily.seedFor(2027, 1, 15),
            MonthlyDaily.specFor(2027, 1, 15).seed,
        )
        val seeds = HashSet<Long>()
        var count = 0
        for (year in 2026..2035) {
            for (month in 1..12) {
                for (spec in MonthlyDaily.specsForMonth(year, month)) {
                    seeds += spec.seed
                    count++
                }
            }
        }
        assertEquals("every date in 10 years has a unique artwork seed", count, seeds.size)
        assertNotEquals(MonthlyDaily.seedFor(2027, 1, 1), MonthlyDaily.seedFor(2028, 1, 1))
        assertNotEquals(MonthlyDaily.seedFor(2027, 1, 1), MonthlyDaily.seedFor(2027, 2, 1))
    }

    @Test
    fun `daily puzzles are hard and rise through the month`() {
        for ((year, month) in listOf(2027 to 1, 2027 to 2, 2028 to 2, 2027 to 4)) {
            val specs = MonthlyDaily.specsForMonth(year, month)
            assertTrue(specs.all { it.pieceCount in 100..144 })
            assertEquals(100, specs.first().pieceCount)
            assertEquals(144, specs.last().pieceCount)
            assertTrue(
                "piece counts never decrease through the month",
                specs.zipWithNext().all { (a, b) -> b.pieceCount >= a.pieceCount },
            )
            assertTrue(specs.all { Difficulty.label(it.pieceCount) in listOf("Medium", "Hard") })
        }
    }

    @Test
    fun `adjacent days never share a theme`() {
        for (month in 1..12) {
            val specs = MonthlyDaily.specsForMonth(2027, month)
            assertTrue(specs.zipWithNext().all { (a, b) -> a.theme != b.theme })
        }
    }

    @Test
    fun `only today is unlocked, missed and future stay locked`() {
        val today = DailyDates.toEpochDay(2027, 1, 15)
        val completed = setOf(today - 2)
        assertEquals(DailyDayState.TODAY, MonthlyDaily.stateFor(today, today, completed))
        assertTrue(MonthlyDaily.isPlayable(today, today, completed))
        // Yesterday not completed on its date: missed and locked forever.
        assertEquals(DailyDayState.MISSED, MonthlyDaily.stateFor(today - 1, today, completed))
        assertFalse(MonthlyDaily.isPlayable(today - 1, today, completed))
        // Future locked.
        assertEquals(DailyDayState.FUTURE, MonthlyDaily.stateFor(today + 1, today, completed))
        assertFalse(MonthlyDaily.isPlayable(today + 1, today, completed))
        // Completed day shows completed, not replayable.
        assertEquals(DailyDayState.COMPLETED, MonthlyDaily.stateFor(today - 2, today, completed))
        assertFalse(MonthlyDaily.isPlayable(today - 2, today, completed))
        // Today already completed: completed, no replay.
        assertEquals(
            DailyDayState.COMPLETED,
            MonthlyDaily.stateFor(today, today, completed + today),
        )
    }

    @Test
    fun `streak counts consecutive days across month boundary`() {
        val jan30 = DailyDates.toEpochDay(2027, 1, 30)
        val jan31 = DailyDates.toEpochDay(2027, 1, 31)
        val feb1 = DailyDates.toEpochDay(2027, 2, 1)
        val feb2 = DailyDates.toEpochDay(2027, 2, 2)
        val completed = setOf(jan30, jan31, feb1)
        // Jan 31 -> Feb 1 keeps the streak.
        assertEquals(3, DailyDates.streakDays(completed, feb1))
        // Feb 2 not played yet: streak still alive.
        assertEquals(3, DailyDates.streakDays(completed, feb2))
        assertEquals(3, DailyDates.longestStreakDays(completed))
    }

    @Test
    fun `missed day resets streak to zero and next completion starts at one`() {
        val today = DailyDates.toEpochDay(2027, 3, 10)
        val completed = setOf(today - 4, today - 3, today - 2) // missed yesterday
        assertEquals(0, DailyDates.streakDays(completed, today))
        assertEquals(1, DailyDates.streakDays(completed + today, today))
        assertEquals(3, DailyDates.longestStreakDays(completed + today))
        assertEquals(0, DailyDates.streakDays(emptySet(), today))
    }

    @Test
    fun `month complete only when every date is completed`() {
        val january = (1..31).map { DailyDates.toEpochDay(2027, 1, it) }.toSet()
        assertTrue(MonthlyDaily.isMonthComplete(january, 2027, 1))
        assertEquals(31, MonthlyDaily.completedInMonth(january, 2027, 1))
        val missingOne = january - DailyDates.toEpochDay(2027, 1, 14)
        assertFalse(MonthlyDaily.isMonthComplete(missingOne, 2027, 1))
        assertEquals(30, MonthlyDaily.completedInMonth(missingOne, 2027, 1))
        // January completions never count toward February (rollover fresh).
        assertEquals(0, MonthlyDaily.completedInMonth(january, 2027, 2))
        assertFalse(MonthlyDaily.isMonthComplete(january, 2027, 2))
        // Leap February needs all 29.
        val feb2028 = (1..29).map { DailyDates.toEpochDay(2028, 2, it) }.toSet()
        assertTrue(MonthlyDaily.isMonthComplete(feb2028, 2028, 2))
        assertFalse(MonthlyDaily.isMonthComplete(feb2028 - DailyDates.toEpochDay(2028, 2, 29), 2028, 2))
    }
}
