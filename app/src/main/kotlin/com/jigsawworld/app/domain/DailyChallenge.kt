package com.jigsawworld.app.domain

import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Local calendar helpers for the daily challenge. `epochDay` is the local date
 * counted in days since 1970-01-01. No `java.time`: minSdk 24, no desugaring.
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

    data class CivilDate(val year: Int, val month: Int, val day: Int)

    /** Inverse of [toEpochDay]. */
    fun civil(epochDay: Long): CivilDate {
        val z = epochDay + 719468L
        val era = Math.floorDiv(z, 146097L)
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val year = if (m <= 2) y + 1 else y
        return CivilDate(year.toInt(), m.toInt(), d.toInt())
    }

    fun isoDate(epochDay: Long): String {
        val date = civil(epochDay)
        return isoDate(date.year, date.month, date.day)
    }

    fun isoDate(year: Int, month: Int, day: Int): String =
        String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day)

    fun fromIso(iso: String): Long? {
        val parts = iso.split('-')
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..daysInMonth(year, month)) return null
        return toEpochDay(year, month, day)
    }

    fun isLeapYear(year: Int): Boolean =
        year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

    /** 28-31 depending on month/year (February honours leap years). */
    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 0
    }

    /** 0 = Monday ... 6 = Sunday. */
    fun dayOfWeek(epochDay: Long): Int = Math.floorMod(epochDay + 3L, 7L).toInt()

    fun weekEpochDays(epochDay: Long): List<Long> {
        val monday = epochDay - dayOfWeek(epochDay)
        return (0L until 7L).map { monday + it }
    }

    /**
     * Completed days in a row, ending today or yesterday. Today not played
     * yet does not break the streak; missing a whole day resets it to 0 and
     * the next completion starts at 1. Counts across month/year bounds.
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

    /** Longest run of consecutive completed days ever. */
    fun longestStreakDays(completedDays: Set<Long>): Int {
        var best = 0
        for (day in completedDays) {
            if (day - 1 in completedDays) continue
            var length = 0
            var cursor = day
            while (cursor in completedDays) {
                length++
                cursor++
            }
            if (length > best) best = length
        }
        return best
    }

    private const val MILLIS_PER_DAY = 86_400_000L
}

/** Artwork themes for generated daily puzzles; adjacent days never repeat. */
enum class DailyTheme(val title: String) {
    MOUNTAIN_LAKE("Mountain Lake"),
    DESERT_OASIS("Desert Oasis"),
    FOREST("Deep Forest"),
    LIGHTHOUSE_COAST("Lighthouse Coast"),
    CITY_NIGHT("City Night"),
    SPACE("Star Voyage"),
    GARDEN("Flower Garden"),
    AUTUMN_HILLS("Autumn Hills"),
    WINTER_VILLAGE("Winter Village"),
    TROPICAL_ISLAND("Tropical Island"),
    CANYON_RIVER("Canyon River"),
    MEADOW_WINDMILL("Meadow Windmill"),
}

/** One date's generated daily puzzle. Same date always gives the same spec. */
data class DailyPuzzleSpec(
    val year: Int,
    val month: Int,
    val day: Int,
    val isoDate: String,
    val seed: Long,
    val rows: Int,
    val columns: Int,
    val theme: DailyTheme,
    val paletteIndex: Int,
) {
    val pieceCount: Int get() = rows * columns
    val challengeKey: String get() = "monthly-v1:$isoDate"
    val puzzleId: String get() = "daily-monthly-$isoDate"
    val monthKey: String get() = MonthlyDaily.monthKey(year, month)
}

enum class DailyDayState {
    /** Today's puzzle: the only unlocked/playable day. */
    TODAY,

    /** Completed on its date: check shown, not replayable for rewards. */
    COMPLETED,

    /** Past day not completed on its date: locked forever (missed). */
    MISSED,

    /** Future day: locked until its date arrives. */
    FUTURE,
}

/**
 * Monthly Daily Challenge.
 *
 * On the 1st of each month a fresh set is generated for that month — one
 * hard puzzle per date (28-31) — and only the current month is ever shown;
 * on the next 1st the old set is gone. Generation is deterministic and
 * offline: the date alone seeds a unique procedural artwork (see
 * DailyArtworkGenerator), so any future month/year works without an app
 * update and no image repeats. A puzzle unlocks only on its own date.
 * Completing every date of a month awards [MONTHLY_REWARD_COINS] once.
 */
object MonthlyDaily {

    const val MONTHLY_REWARD_COINS = 1000
    const val PALETTE_COUNT = 8

    val MONTH_NAMES = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    // Hard grids rising through the month: 100 pieces (10x10, Medium
    // tier, 20 coins) on the 1st to 144 (12x12, Hard tier, 40 coins)
    // on the last day. See LEVEL-PLAN.md.
    private val GRIDS = listOf(
        10 to 10, 11 to 10, 12 to 10, 12 to 11, 12 to 12,
    )

    fun monthKey(year: Int, month: Int): String =
        String.format(Locale.ROOT, "%04d-%02d", year, month)

    fun monthName(month: Int): String = MONTH_NAMES.getOrElse(month - 1) { "" }

    fun specsForMonth(year: Int, month: Int): List<DailyPuzzleSpec> =
        (1..DailyDates.daysInMonth(year, month)).map { day -> specFor(year, month, day) }

    fun specFor(epochDay: Long): DailyPuzzleSpec {
        val date = DailyDates.civil(epochDay)
        return specFor(date.year, date.month, date.day)
    }

    fun specForIso(isoDate: String): DailyPuzzleSpec? =
        DailyDates.fromIso(isoDate)?.let { specFor(it) }

    fun specFor(year: Int, month: Int, day: Int): DailyPuzzleSpec {
        val daysInMonth = DailyDates.daysInMonth(year, month)
        val fraction = if (daysInMonth <= 1) 1.0 else (day - 1).toDouble() / (daysInMonth - 1)
        val target = 100.0 + fraction * (144.0 - 100.0)
        val (rows, columns) = GRIDS.minByOrNull { abs(it.first * it.second - target) }
            ?: GRIDS.last()
        val monthOffset = Math.floorMod(
            mix(year * 12L + month, 0x5DEECE66DL),
            DailyTheme.entries.size.toLong(),
        ).toInt()
        val theme = DailyTheme.entries[(monthOffset + (day - 1) * 5) % DailyTheme.entries.size]
        val paletteIndex = Math.floorMod(
            mix(year * 372L + month * 31L + day, 0xB5297A4DL),
            PALETTE_COUNT.toLong(),
        ).toInt()
        return DailyPuzzleSpec(
            year = year,
            month = month,
            day = day,
            isoDate = DailyDates.isoDate(year, month, day),
            seed = seedFor(year, month, day),
            rows = rows,
            columns = columns,
            theme = theme,
            paletteIndex = paletteIndex,
        )
    }

    /**
     * Unique, stable artwork seed for one date (SplitMix64 finalizer over a
     * date-packed value): different dates/months/years are unrelated, the
     * same date always gives the same seed across restarts and years.
     */
    fun seedFor(year: Int, month: Int, day: Int): Long {
        val packed = (year.toLong() shl 32) or (month.toLong() shl 8) or day.toLong()
        return mix(packed, DAILY_SEED_SALT)
    }

    private fun mix(value: Long, salt: Long): Long {
        var z = value xor salt
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** Calendar state of one day. Only [DailyDayState.TODAY] is playable. */
    fun stateFor(dayEpoch: Long, todayEpoch: Long, completedDays: Set<Long>): DailyDayState = when {
        dayEpoch in completedDays -> DailyDayState.COMPLETED
        dayEpoch == todayEpoch -> DailyDayState.TODAY
        dayEpoch < todayEpoch -> DailyDayState.MISSED
        else -> DailyDayState.FUTURE
    }

    fun isPlayable(dayEpoch: Long, todayEpoch: Long, completedDays: Set<Long>): Boolean =
        stateFor(dayEpoch, todayEpoch, completedDays) == DailyDayState.TODAY

    /** Completed count inside one month; old months never leak into a new one. */
    fun completedInMonth(completedDays: Set<Long>, year: Int, month: Int): Int {
        val first = DailyDates.toEpochDay(year, month, 1)
        val total = DailyDates.daysInMonth(year, month)
        return (0 until total).count { offset -> first + offset in completedDays }
    }

    /** True only when every date of the month was completed on its date. */
    fun isMonthComplete(completedDays: Set<Long>, year: Int, month: Int): Boolean =
        completedInMonth(completedDays, year, month) == DailyDates.daysInMonth(year, month)

    private const val DAILY_SEED_SALT = 0x4A49475341572D31L
}
