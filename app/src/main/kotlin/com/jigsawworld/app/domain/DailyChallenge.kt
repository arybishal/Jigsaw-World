package com.jigsawworld.app.domain

import com.jigsawworld.app.data.catalog.Catalog
import com.jigsawworld.app.data.catalog.ClassicLevel
import com.jigsawworld.gameengine.daily.DailySelector
import com.jigsawworld.gameengine.shuffle.DeterministicShuffle
import java.util.Locale
import java.util.TimeZone

/**
 * Local calendar helpers for the daily challenge. `epochDay` is the local date
 * counted in days since 1970-01-01, so the same local date always gives the same
 * value. No `java.time` calls: minSdk is 24 and desugaring is not enabled.
 */
object DailyDates {

    fun epochDayOf(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val offset = timeZone.getOffset(epochMillis)
        return Math.floorDiv(epochMillis + offset, MILLIS_PER_DAY)
    }

    fun todayEpochDay(nowMillis: Long = System.currentTimeMillis()): Long = epochDayOf(nowMillis)

    /** Proleptic Gregorian conversion (Howard Hinnant's days_from_civil). */
    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = Math.floorDiv(y.toLong(), 400L)
        val yoe = y - era * 400
        val mp = if (month > 2) month - 3 else month + 9
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365L + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    /** ISO local date `yyyy-MM-dd`. */
    fun isoDate(epochDay: Long): String {
        var z = epochDay + 719468L
        val era = Math.floorDiv(z, 146097L)
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val year = if (m <= 2) y + 1 else y
        return String.format(Locale.ROOT, "%04d-%02d-%02d", year, m, d)
    }

    fun fromIso(iso: String): Long? {
        val parts = iso.split('-')
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return toEpochDay(year, month, day)
    }

    /** 0 = Monday ... 6 = Sunday. */
    fun dayOfWeek(epochDay: Long): Int = Math.floorMod(epochDay + 3L, 7L).toInt()

    /** The seven local dates of the week that contains `epochDay`, Monday first. */
    fun weekEpochDays(epochDay: Long): List<Long> {
        val monday = epochDay - dayOfWeek(epochDay)
        return (0L until 7L).map { monday + it }
    }

    /**
     * Completed days in a row, ending today or yesterday. A day that is not
     * completed yet does not break the streak until it is over.
     */
    fun streakDays(completedDays: Set<Long>, today: Long): Int {
        var day = when {
            today in completedDays -> today
            (today - 1) in completedDays -> today - 1
            else -> return 0
        }
        var count = 0
        while (day in completedDays) {
            count++
            day--
        }
        return count
    }

    private const val MILLIS_PER_DAY = 86_400_000L
}

/**
 * Daily challenge selection. The pool is a fixed 30-level spread over the
 * catalog, so every month repeats the same images and no extra assets are
 * needed. The puzzle for one local date never changes, offline.
 */
object DailyChallenge {
    const val POOL_SIZE = 30
    private const val POOL_SEED = 0x1A2B3C4D5E6F7788L

    fun pool(catalog: Catalog): List<ClassicLevel> {
        val levels = catalog.levels
        if (levels.size <= POOL_SIZE) return levels
        val order = DeterministicShuffle.shuffledPieceOrder(levels.size, POOL_SEED)
        return order.take(POOL_SIZE).map { levels[it] }
    }

    fun levelFor(catalog: Catalog, epochDay: Long): ClassicLevel {
        val pool = pool(catalog)
        return pool[DailySelector.selectPoolIndex(pool.size, epochDay)]
    }

    fun challengeKey(catalog: Catalog, epochDay: Long): String =
        DailySelector.challengeKey(DailyDates.isoDate(epochDay), catalog.version)

    /** Session puzzle id. Changes with the date, so yesterday's session is not resumed. */
    fun puzzleId(catalog: Catalog, epochDay: Long): String =
        "daily-" + challengeKey(catalog, epochDay).replace(':', '-')
}
