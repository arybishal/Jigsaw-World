package com.jigsawworld.app.domain

import com.jigsawworld.app.data.catalog.Catalog
import com.jigsawworld.app.data.catalog.ClassicLevel
import com.jigsawworld.app.data.catalog.LevelLicense
import com.jigsawworld.app.data.catalog.PuzzleCollection
import java.util.TimeZone
import org.junit.Assert.assertEquals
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
    fun `week starts on monday and holds seven days`() {
        val day = DailyDates.fromIso("2026-12-28")!! // Monday
        val week = DailyDates.weekEpochDays(day)
        assertEquals(7, week.size)
        assertEquals(day, week.first())
        assertEquals(0, DailyDates.dayOfWeek(week.first()))
        assertEquals(6, DailyDates.dayOfWeek(week.last()))
        assertEquals("2026-12-28", DailyDates.isoDate(week.first()))
        assertEquals("2027-01-03", DailyDates.isoDate(week.last()))
    }

    @Test
    fun `streak counts back from today or yesterday`() {
        val today = DailyDates.fromIso("2026-12-28")!!
        val completed = setOf(today, today - 1, today - 2)
        assertEquals(3, DailyDates.streakDays(completed, today))
        assertEquals(0, DailyDates.streakDays(emptySet(), today))
        assertEquals(1, DailyDates.streakDays(setOf(today), today))
        // A gap stops the count.
        assertEquals(2, DailyDates.streakDays(setOf(today, today - 1, today - 3), today))
        // Today is not played yet; yesterday still counts.
        assertEquals(2, DailyDates.streakDays(setOf(today - 1, today - 2), today))
        // Missed both today and yesterday.
        assertEquals(0, DailyDates.streakDays(setOf(today - 2), today))
    }

    @Test
    fun `daily puzzle is stable for one date and changes the next day`() {
        val catalog = catalog(100)
        val today = DailyDates.fromIso("2026-12-28")!!
        val first = DailyChallenge.levelFor(catalog, today)
        assertEquals(first.id, DailyChallenge.levelFor(catalog, today).id)
        assertNotEquals(first.id, DailyChallenge.levelFor(catalog, today + 1).id)
        val pool = DailyChallenge.pool(catalog)
        assertEquals(DailyChallenge.POOL_SIZE, pool.size)
        assertEquals(pool.size, pool.map { it.id }.toSet().size)
        assertTrue(pool.any { it.id == first.id })
    }

    @Test
    fun `challenge key and puzzle id follow the date and catalog version`() {
        val catalog = catalog(100)
        val day = DailyDates.fromIso("2026-12-28")!!
        assertEquals("v1:2026-12-28", DailyChallenge.challengeKey(catalog, day))
        assertEquals("daily-v1-2026-12-28", DailyChallenge.puzzleId(catalog, day))
        assertNotEquals(
            DailyChallenge.puzzleId(catalog, day),
            DailyChallenge.puzzleId(catalog, day + 1),
        )
    }

    private fun catalog(count: Int): Catalog {
        val levels = (1..count).map { number ->
            ClassicLevel(
                id = "nature-${number.toString().padStart(2, '0')}",
                number = number,
                title = "Level $number",
                imagePath = "classic/nature/$number.jpg",
                pieceCount = 12,
                rows = 3,
                columns = 4,
                license = LevelLicense("t", "c", "CC0", "s"),
                collectionId = "nature",
                collectionTitle = "Nature",
                indexInCollection = number - 1,
            )
        }
        return Catalog(
            version = 1,
            collections = listOf(
                PuzzleCollection(
                    id = "nature",
                    title = "Nature",
                    description = "",
                    coverPath = "classic/nature/1.jpg",
                    sortOrder = 0,
                    levels = levels,
                ),
            ),
        )
    }
}
