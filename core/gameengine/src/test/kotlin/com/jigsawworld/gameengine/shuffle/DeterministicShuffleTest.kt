package com.jigsawworld.gameengine.shuffle

import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import com.jigsawworld.gameengine.session.PuzzleProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicShuffleTest {

    @Test
    fun `same seed gives the same order`() {
        val first = DeterministicShuffle.shuffledPieceOrder(100, seed = 20261227L)
        val second = DeterministicShuffle.shuffledPieceOrder(100, seed = 20261227L)
        assertEquals(first, second)
    }

    @Test
    fun `different seeds give different orders`() {
        val first = DeterministicShuffle.shuffledPieceOrder(100, seed = 1L)
        val second = DeterministicShuffle.shuffledPieceOrder(100, seed = 2L)
        assertNotEquals(first, second)
    }

    @Test
    fun `order is a full permutation`() {
        for (count in listOf(9, 16, 36, 64, 100, 144, 256)) {
            val order = DeterministicShuffle.shuffledPieceOrder(count, seed = 55L)
            assertEquals(count, order.size)
            assertEquals((0 until count).toSet(), order.toSet())
        }
    }

    @Test
    fun `session start uses the seeded tray order`() {
        val config = PuzzleConfig(
            puzzleId = "shuffle-test",
            sourceType = PuzzleSourceType.DAILY,
            imageRef = "daily.webp",
            grid = Grid(rows = 4, columns = 4),
            seed = 777L,
        )
        val progress = PuzzleProgress.start(config)
        assertEquals(DeterministicShuffle.shuffledPieceOrder(16, 777L), progress.trayOrder)
        assertEquals(16, progress.remainingPieceIds.size)
        assertTrue(progress.placedPieceIds.isEmpty())
    }
}
