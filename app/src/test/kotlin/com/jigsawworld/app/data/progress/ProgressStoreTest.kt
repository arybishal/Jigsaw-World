package com.jigsawworld.app.data.progress

import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import com.jigsawworld.gameengine.session.PuzzleProgress
import com.jigsawworld.gameengine.session.SessionSnapshot
import com.jigsawworld.gameengine.session.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProgressStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun store() = ProgressStore(folder.newFolder())

    private fun config(seed: Long = 7L) = PuzzleConfig(
        puzzleId = "nature-01",
        sourceType = PuzzleSourceType.CLASSIC,
        imageRef = "classic/nature/01.jpg",
        grid = Grid(rows = 3, columns = 4),
        seed = seed,
    )

    @Test
    fun sessionRoundTripRestoresProgress() {
        val store = store()
        val progress = PuzzleProgress.start(config())
        val placed = (progress.tryPlace(0, com.jigsawworld.gameengine.geometry.Vec2(0.0, 0.0)))
        assertTrue(placed is com.jigsawworld.gameengine.session.PlacementOutcome.Accepted)
        val accepted = (placed as com.jigsawworld.gameengine.session.PlacementOutcome.Accepted).progress

        store.saveSession(SessionSnapshot.from(accepted))
        val restored = store.loadSession()

        assertEquals(accepted.placedPieceIds, restored?.placedPieceIds)
        assertEquals(accepted.trayOrder, restored?.trayOrder)
        assertEquals(accepted.config.seed, restored?.seed)
        assertEquals(PuzzleSourceType.CLASSIC, restored?.sourceType)
    }

    @Test
    fun clearedSessionReturnsNull() {
        val store = store()
        store.saveSession(SessionSnapshot.from(PuzzleProgress.start(config())))
        store.clearSession()
        assertNull(store.loadSession())
    }

    @Test
    fun corruptSessionIsIgnored() {
        val directory = folder.newFolder()
        val store = ProgressStore(directory)
        java.io.File(directory, ProgressStore.SESSION_FILE).writeText("not a snapshot")
        assertNull(store.loadSession())
    }

    @Test
    fun completionKeepsBestTimeStarsAndCountsAttempts() {
        val store = store()
        val first = store.recordCompletion("nature-01", elapsedMillis = 200_000L, stars = 2, completedAtEpochMillis = 1_000L)
        assertEquals(200_000L, first.bestElapsedMillis)
        assertEquals(2, first.stars)
        assertEquals(1, first.attempts)

        val second = store.recordCompletion("nature-01", elapsedMillis = 300_000L, stars = 3, completedAtEpochMillis = 2_000L)
        assertEquals(200_000L, second.bestElapsedMillis)
        assertEquals(3, second.stars)
        assertEquals(2, second.attempts)

        val reloaded = store.loadLevelProgress()
        assertEquals(1, reloaded.size)
        assertEquals(200_000L, reloaded.getValue("nature-01").bestElapsedMillis)
    }

    @Test
    fun statusSurvivesTheRoundTripAsPaused() {
        val store = store()
        val paused = PuzzleProgress.start(config()).withStatus(SessionStatus.PAUSED)
        store.saveSession(SessionSnapshot.from(paused))
        assertEquals(SessionStatus.PAUSED, store.loadSession()?.status)
    }
}
