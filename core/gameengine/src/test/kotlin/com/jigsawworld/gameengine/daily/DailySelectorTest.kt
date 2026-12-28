package com.jigsawworld.gameengine.daily

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailySelectorTest {

    @Test
    fun `same date and pool always give the same index`() {
        for (day in listOf(0L, 1L, 20_000L, 21_000L)) {
            assertEquals(
                DailySelector.selectPoolIndex(30, day),
                DailySelector.selectPoolIndex(30, day),
            )
        }
    }

    @Test
    fun `index stays inside the pool`() {
        for (day in -100L..100L) {
            val index = DailySelector.selectPoolIndex(30, day)
            assertTrue("index $index out of range", index in 0 until 30)
        }
    }

    @Test
    fun `index cycles once per pool size and works before the epoch`() {
        assertEquals(DailySelector.selectPoolIndex(30, 5L), DailySelector.selectPoolIndex(30, 35L))
        assertEquals(25, DailySelector.selectPoolIndex(30, -5L))
    }

    @Test
    fun `different days give different puzzles inside one cycle`() {
        for (day in 0L until 29L) {
            assertNotEquals(
                DailySelector.selectPoolIndex(30, day),
                DailySelector.selectPoolIndex(30, day + 1),
            )
        }
    }

    @Test
    fun `challenge key is stable and tied to catalog version`() {
        val key = DailySelector.challengeKey("2026-12-27", 1)
        assertEquals("v1:2026-12-27", key)
        assertEquals(key, DailySelector.challengeKey("2026-12-27", 1))
        assertNotEquals(key, DailySelector.challengeKey("2026-12-27", 2))
        assertNotEquals(key, DailySelector.challengeKey("2026-12-28", 1))
    }
}
