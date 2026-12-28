package com.jigsawworld.app.data.progress

import com.jigsawworld.app.domain.AchievementState
import com.jigsawworld.app.domain.Achievements
import com.jigsawworld.app.domain.DailyDates

/**
 * Computes achievement progress from committed completions and daily results,
 * and stores each unlock once. All calls do file IO, so use a background
 * dispatcher.
 */
class AchievementRepository(
    private val achievementStore: AchievementStore,
    private val completionStore: CompletionStore,
    private val dailyStore: DailyStore,
) {

    /** Returns every achievement with progress; new unlocks are written. */
    fun refresh(nowMillis: Long = System.currentTimeMillis()): List<AchievementState> {
        val completions = completionStore.list()
        val dailyDays = dailyStore.list().mapNotNull { DailyDates.fromIso(it.isoDate) }.toSet()
        val today = DailyDates.epochDayOf(nowMillis)
        val stats = Achievements.statsFor(
            completions = completions,
            dailyStreak = DailyDates.streakDays(dailyDays, today),
        )
        val unlocked = achievementStore.unlockedAt()
        val missing = Achievements.newlyUnlocked(stats, unlocked.keys)
        val all = if (missing.isEmpty()) unlocked else achievementStore.recordUnlocked(missing, nowMillis)
        return Achievements.evaluate(stats, all)
    }
}
