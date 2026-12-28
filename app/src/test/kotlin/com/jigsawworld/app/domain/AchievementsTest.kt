package com.jigsawworld.app.domain

import com.jigsawworld.app.data.progress.CompletionRecord
import com.jigsawworld.app.data.progress.CompletionSource
import com.jigsawworld.app.data.progress.AchievementStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AchievementsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun completion(
        id: String,
        source: CompletionSource = CompletionSource.CLASSIC,
        pieces: Int = 12,
        stars: Int = 3,
    ) = CompletionRecord(
        completionId = id,
        source = source,
        sourceId = id,
        title = "t",
        imageRef = "i",
        assetImage = source != CompletionSource.CUSTOM,
        pieceCount = pieces,
        elapsedMillis = 1_000L,
        stars = stars,
        completedAtEpochMillis = 1L,
    )

    @Test
    fun emptyProgressUnlocksNothing() {
        val stats = Achievements.statsFor(emptyList(), dailyStreak = 0)
        val states = Achievements.evaluate(stats, emptyMap())
        assertTrue(states.none { it.isUnlocked })
        assertEquals(0L, states.first { it.spec.id == AchievementId.FIRST_FINISH }.displayProgress)
    }

    @Test
    fun firstFinishCustomDailyAndPieceMasterUnlock() {
        val stats = Achievements.statsFor(
            listOf(
                completion("a"),
                completion("b", source = CompletionSource.CUSTOM),
                completion("c", source = CompletionSource.DAILY),
                completion("d", pieces = 144),
            ),
            dailyStreak = 3,
        )
        val states = Achievements.evaluate(stats, emptyMap()).associateBy { it.spec.id }
        assertTrue(states.getValue(AchievementId.FIRST_FINISH).isUnlocked)
        assertTrue(states.getValue(AchievementId.PHOTO_CREATOR).isUnlocked)
        assertTrue(states.getValue(AchievementId.DAILY_FIRST).isUnlocked)
        assertTrue(states.getValue(AchievementId.DAILY_STREAK_3).isUnlocked)
        assertTrue(states.getValue(AchievementId.PIECE_MASTER).isUnlocked)
        assertFalse(states.getValue(AchievementId.PUZZLE_EXPLORER).isUnlocked)
        assertEquals(4L, states.getValue(AchievementId.PUZZLE_EXPLORER).displayProgress)
    }

    @Test
    fun progressIsCappedAtTargetForDisplay() {
        val stats = Achievements.statsFor(
            (1..20).map { completion("c$it") },
            dailyStreak = 9,
        )
        val states = Achievements.evaluate(stats, emptyMap()).associateBy { it.spec.id }
        assertEquals(10L, states.getValue(AchievementId.PUZZLE_EXPLORER).displayProgress)
        assertEquals(3L, states.getValue(AchievementId.DAILY_STREAK_3).displayProgress)
        assertEquals(50L, states.getValue(AchievementId.STAR_COLLECTOR).displayProgress)
        assertTrue(states.getValue(AchievementId.STAR_COLLECTOR).isUnlocked)
    }

    @Test
    fun unlockIsStoredOnceAndSurvivesReload() {
        val directory = folder.newFolder()
        val store = AchievementStore(directory)
        val first = store.recordUnlocked(listOf(AchievementId.FIRST_FINISH), atEpochMillis = 500L)
        assertEquals(500L, first.getValue(AchievementId.FIRST_FINISH))

        val again = store.recordUnlocked(
            listOf(AchievementId.FIRST_FINISH, AchievementId.PHOTO_CREATOR),
            atEpochMillis = 9_000L,
        )
        assertEquals(500L, again.getValue(AchievementId.FIRST_FINISH))
        assertEquals(9_000L, again.getValue(AchievementId.PHOTO_CREATOR))

        val reloaded = AchievementStore(directory).unlockedAt()
        assertEquals(500L, reloaded.getValue(AchievementId.FIRST_FINISH))
        assertEquals(2, reloaded.size)
    }

    @Test
    fun newlyUnlockedSkipsStoredIds() {
        val stats = Achievements.statsFor(listOf(completion("a")), dailyStreak = 0)
        assertEquals(
            listOf(AchievementId.FIRST_FINISH),
            Achievements.newlyUnlocked(stats, emptySet()),
        )
        assertTrue(Achievements.newlyUnlocked(stats, setOf(AchievementId.FIRST_FINISH)).isEmpty())
    }
}
