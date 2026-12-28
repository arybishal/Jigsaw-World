package com.jigsawworld.app.data.progress

import com.jigsawworld.app.domain.DailyDates
import com.jigsawworld.app.domain.MonthlyDaily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MonthlyRewardStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `monthly reward claims exactly once per month`() {
        val dir = folder.newFolder()
        val store = MonthlyRewardStore(dir)
        assertFalse(store.isClaimed("2027-01"))
        assertTrue(store.claim("2027-01", 1_000L))
        // Re-entry / restart / replay can never claim it again.
        assertFalse(store.claim("2027-01", 2_000L))
        assertFalse(MonthlyRewardStore(dir).claim("2027-01", 3_000L))
        assertTrue(MonthlyRewardStore(dir).isClaimed("2027-01"))
        // A new month can claim its own reward.
        assertTrue(MonthlyRewardStore(dir).claim("2027-02", 4_000L))
        assertEquals(setOf("2027-01", "2027-02"), MonthlyRewardStore(dir).claimedMonths())
    }

    @Test
    fun `all-complete month awards 1000 exactly once, incomplete awards nothing`() {
        val dir = folder.newFolder()
        val coins = CoinStore(dir)
        val rewards = MonthlyRewardStore(dir)
        // Simulate the completion check: award only if month complete + claim wins.
        fun checkMonth(completedDays: Set<Long>, year: Int, month: Int): Int {
            if (!MonthlyDaily.isMonthComplete(completedDays, year, month)) return 0
            if (!rewards.claim(MonthlyDaily.monthKey(year, month), 5_000L)) return 0
            coins.awardCoins(MonthlyDaily.MONTHLY_REWARD_COINS)
            return MonthlyDaily.MONTHLY_REWARD_COINS
        }
        val january = (1..31).map { DailyDates.toEpochDay(2027, 1, it) }.toSet()
        assertEquals(1000, checkMonth(january, 2027, 1))
        assertEquals(1000, coins.balance())
        assertEquals(0, checkMonth(january, 2027, 1)) // never twice
        assertEquals(1000, coins.balance())
        // Incomplete February (one missed day): no award at rollover.
        val february = (1..28).map { DailyDates.toEpochDay(2027, 2, it) }.toSet() -
            DailyDates.toEpochDay(2027, 2, 9)
        assertEquals(0, checkMonth(february, 2027, 2))
        assertEquals(1000, coins.balance())
        assertFalse(rewards.isClaimed("2027-02"))
    }
}
