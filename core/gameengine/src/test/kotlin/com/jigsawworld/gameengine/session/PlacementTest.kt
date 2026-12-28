package com.jigsawworld.gameengine.session

import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacementTest {

    private fun config(rows: Int = 3, columns: Int = 3): PuzzleConfig = PuzzleConfig(
        puzzleId = "placement-test",
        sourceType = PuzzleSourceType.CUSTOM,
        imageRef = "photo.webp",
        grid = Grid(rows, columns),
        seed = 12L,
    )

    private fun accepted(outcome: PlacementOutcome): PuzzleProgress {
        assertTrue("expected Accepted, got $outcome", outcome is PlacementOutcome.Accepted)
        return (outcome as PlacementOutcome.Accepted).progress
    }

    private fun rejected(outcome: PlacementOutcome): DropRejection {
        assertTrue("expected Rejected, got $outcome", outcome is PlacementOutcome.Rejected)
        return (outcome as PlacementOutcome.Rejected).reason
    }

    @Test
    fun `correct drop snaps to the target`() {
        val start = PuzzleProgress.start(config())
        val piece = 5 // row 1, column 2 in a 3x3 grid
        val next = accepted(start.tryPlace(piece, Vec2(1.9, 1.1)))
        assertTrue(piece in next.placedPieceIds)
        assertEquals(SessionStatus.ACTIVE, next.status)
        assertEquals(8, next.remainingPieceIds.size)
    }

    @Test
    fun `drop within tolerance is accepted on the exact boundary`() {
        val start = PuzzleProgress.start(config())
        val piece = 4 // row 1, column 1
        val next = accepted(start.tryPlace(piece, Vec2(1.0 + 0.30, 1.0 - 0.30)))
        assertTrue(piece in next.placedPieceIds)
    }

    @Test
    fun `drop outside tolerance is rejected`() {
        val start = PuzzleProgress.start(config())
        val piece = 4
        assertEquals(
            DropRejection.TOO_FAR_FROM_TARGET,
            rejected(start.tryPlace(piece, Vec2(1.0 + 0.31, 1.0))),
        )
        assertEquals(
            DropRejection.TOO_FAR_FROM_TARGET,
            rejected(start.tryPlace(piece, Vec2(1.0, 1.0 - 0.31))),
        )
    }

    @Test
    fun `piece never lands on another piece's cell`() {
        val start = PuzzleProgress.start(config())
        val piece = 0 // target (0,0)
        assertEquals(
            DropRejection.TOO_FAR_FROM_TARGET,
            rejected(start.tryPlace(piece, Vec2(1.0, 1.0))),
        )
    }

    @Test
    fun `unknown piece is rejected`() {
        val start = PuzzleProgress.start(config())
        assertEquals(DropRejection.UNKNOWN_PIECE, rejected(start.tryPlace(99, Vec2(0.0, 0.0))))
        assertEquals(DropRejection.UNKNOWN_PIECE, rejected(start.tryPlace(-1, Vec2(0.0, 0.0))))
    }

    @Test
    fun `duplicate placement is rejected`() {
        val start = PuzzleProgress.start(config())
        val piece = 4
        val once = accepted(start.tryPlace(piece, Vec2(1.0, 1.0)))
        assertEquals(
            DropRejection.PIECE_ALREADY_PLACED,
            rejected(once.tryPlace(piece, Vec2(1.0, 1.0))),
        )
    }

    @Test
    fun `paused or abandoned session rejects drops`() {
        val start = PuzzleProgress.start(config())
        assertEquals(
            DropRejection.SESSION_NOT_ACTIVE,
            rejected(start.withStatus(SessionStatus.PAUSED).tryPlace(0, Vec2(0.0, 0.0))),
        )
        assertEquals(
            DropRejection.SESSION_NOT_ACTIVE,
            rejected(start.withStatus(SessionStatus.ABANDONED).tryPlace(0, Vec2(0.0, 0.0))),
        )
    }

    @Test
    fun `completion needs every piece once and then locks the puzzle`() {
        val start = PuzzleProgress.start(config(rows = 2, columns = 2))
        val first = accepted(start.tryPlace(0, Vec2(0.0, 0.0)))
        val second = accepted(first.tryPlace(1, Vec2(1.0, 0.0)))
        val third = accepted(second.tryPlace(2, Vec2(0.0, 1.0)))
        assertEquals(SessionStatus.ACTIVE, third.status)
        assertTrue(!third.isComplete)

        val done = accepted(third.tryPlace(3, Vec2(1.0, 1.0)))
        assertTrue(done.isComplete)
        assertEquals(SessionStatus.COMPLETED, done.status)
        assertEquals(4, done.placedPieceIds.size)

        assertEquals(
            DropRejection.PUZZLE_ALREADY_COMPLETE,
            rejected(done.tryPlace(0, Vec2(0.0, 0.0))),
        )
    }

    @Test
    fun `hint picks the first unplaced piece in tray order and never auto-places`() {
        val start = PuzzleProgress.start(config())
        val hint = start.hintTargetPieceId()
        assertEquals(start.trayOrder.first(), hint)
        val after = accepted(start.tryPlace(start.trayOrder[1], Vec2(
            start.config.grid.columnOf(start.trayOrder[1]).toDouble(),
            start.config.grid.rowOf(start.trayOrder[1]).toDouble(),
        )))
        assertEquals(start.trayOrder.first(), after.hintTargetPieceId())
        assertEquals(0, after.hintsUsed)
        assertTrue(start.hintTargetPieceId() != null)
        assertTrue(start.placedPieceIds.isEmpty())
        assertEquals(1, start.withHintUsed().hintsUsed)
        assertTrue(start.withHintUsed().placedPieceIds.isEmpty())
    }
}
