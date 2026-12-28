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

    private fun freePlaced(outcome: PlacementOutcome): PuzzleProgress {
        assertTrue("expected FreePlaced, got $outcome", outcome is PlacementOutcome.FreePlaced)
        return (outcome as PlacementOutcome.FreePlaced).progress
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
    fun `drop outside tolerance free-places where dropped and does not count`() {
        val start = PuzzleProgress.start(config())
        val piece = 4 // target (1,1)
        val next = freePlaced(start.tryPlace(piece, Vec2(1.0 + 0.31, 1.0)))
        assertTrue(piece !in next.placedPieceIds)
        assertEquals(Vec2(1.31, 1.0), next.freePositions[piece])
        assertTrue(piece !in next.remainingPieceIds)
        assertEquals(SessionStatus.ACTIVE, next.status)
        assertTrue(!next.isComplete)

        val other = freePlaced(start.tryPlace(piece, Vec2(1.0, 1.0 - 0.31)))
        assertEquals(Vec2(1.0, 0.69), other.freePositions[piece])
        assertTrue(other.placedPieceIds.isEmpty())
    }

    @Test
    fun `piece can free-place on another piece's cell`() {
        val start = PuzzleProgress.start(config())
        val piece = 0 // target (0,0)
        val next = freePlaced(start.tryPlace(piece, Vec2(1.0, 1.0)))
        assertEquals(Vec2(1.0, 1.0), next.freePositions[piece])
        assertTrue(next.placedPieceIds.isEmpty())
    }

    @Test
    fun `free piece can be dragged again, then locks only on perfect match`() {
        val start = PuzzleProgress.start(config())
        val piece = 4 // target (1,1)
        val free = freePlaced(start.tryPlace(piece, Vec2(0.2, 2.1)))
        val moved = freePlaced(free.tryPlace(piece, Vec2(2.0, 0.0)))
        assertEquals(Vec2(2.0, 0.0), moved.freePositions[piece])
        assertTrue(moved.placedPieceIds.isEmpty())

        val locked = accepted(moved.tryPlace(piece, Vec2(1.05, 0.95)))
        assertTrue(piece in locked.placedPieceIds)
        assertTrue(piece !in locked.freePositions)
    }

    @Test
    fun `free placement is clamped inside the board`() {
        val start = PuzzleProgress.start(config())
        val next = freePlaced(start.tryPlace(4, Vec2(-5.0, 99.0)))
        assertEquals(Vec2(0.0, 2.0), next.freePositions[4])
        val corner = freePlaced(start.tryPlace(4, Vec2(99.0, -5.0)))
        assertEquals(Vec2(2.0, 0.0), corner.freePositions[4])
    }

    @Test
    fun `free placement clamp range keeps tabs inside the board`() {
        val start = PuzzleProgress.start(config())
        // Caller-narrowed range (outline incl. tabs): x in 0.2..1.8, y in 0.1..1.9.
        val next = freePlaced(
            start.tryPlace(
                4, Vec2(-5.0, 99.0),
                freeClampMin = Vec2(0.2, 0.1),
                freeClampMax = Vec2(1.8, 1.9),
            ),
        )
        assertEquals(Vec2(0.2, 1.9), next.freePositions[4])
        val corner = freePlaced(
            start.tryPlace(
                4, Vec2(99.0, -5.0),
                freeClampMin = Vec2(0.2, 0.1),
                freeClampMax = Vec2(1.8, 1.9),
            ),
        )
        assertEquals(Vec2(1.8, 0.1), corner.freePositions[4])
        // Snap check still uses the raw drop, not the clamped position.
        val locked = accepted(
            start.tryPlace(
                4, Vec2(1.0, 1.0),
                freeClampMin = Vec2(0.2, 0.1),
                freeClampMax = Vec2(1.8, 1.9),
            ),
        )
        assertTrue(4 in locked.placedPieceIds)
    }

    @Test
    fun `last moved free piece is on top`() {
        val start = PuzzleProgress.start(config())
        var next = freePlaced(start.tryPlace(0, Vec2(1.0, 1.0)))
        next = freePlaced(next.tryPlace(1, Vec2(1.0, 1.0)))
        assertEquals(listOf(0, 1), next.freePositions.keys.toList())
        next = freePlaced(next.tryPlace(0, Vec2(1.2, 1.0)))
        assertEquals(listOf(1, 0), next.freePositions.keys.toList())
    }

    @Test
    fun `free piece can return to the tray`() {
        val start = PuzzleProgress.start(config())
        val free = freePlaced(start.tryPlace(4, Vec2(0.0, 2.0)))
        assertTrue(4 !in free.remainingPieceIds)
        val back = free.returnToTray(4)
        assertTrue(back.freePositions.isEmpty())
        assertTrue(4 in back.remainingPieceIds)
        // No-op for a tray piece.
        assertEquals(back, back.returnToTray(4))
    }

    @Test
    fun `free pieces never complete the puzzle`() {
        var progress = PuzzleProgress.start(config(rows = 2, columns = 2))
        // Every piece free on the board, none on its own target.
        progress = freePlaced(progress.tryPlace(0, Vec2(1.0, 1.0)))
        progress = freePlaced(progress.tryPlace(1, Vec2(0.0, 1.0)))
        progress = freePlaced(progress.tryPlace(2, Vec2(1.0, 0.0)))
        progress = freePlaced(progress.tryPlace(3, Vec2(0.0, 0.0)))
        assertTrue(progress.remainingPieceIds.isEmpty())
        assertTrue(progress.placedPieceIds.isEmpty())
        assertTrue(!progress.isComplete)
        assertEquals(SessionStatus.ACTIVE, progress.status)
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

    @Test
    fun `magnet selects up to three tray pieces first`() {
        val start = PuzzleProgress.start(config(rows = 4, columns = 4))
        val targets = start.magnetTargetPieceIds()
        assertEquals(3, targets.size)
        assertEquals(start.remainingPieceIds.take(3), targets)
        // Locked pieces are never selected again.
        var progress = start
        for (pieceId in targets) progress = progress.autoPlace(pieceId)
        assertEquals(3, progress.placedPieceIds.size)
        val next = progress.magnetTargetPieceIds()
        assertEquals(3, next.size)
        assertTrue(next.none { it in progress.placedPieceIds })
    }

    @Test
    fun `magnet takes free board pieces when tray has fewer than three`() {
        var progress = PuzzleProgress.start(config(rows = 2, columns = 3)) // 6 pieces
        // Lock 2, free-place 2 on the board, leaving 2 in the tray.
        progress = progress.autoPlace(progress.trayOrder[0])
        progress = progress.autoPlace(progress.trayOrder[1])
        val freeA = progress.trayOrder[2]
        val freeB = progress.trayOrder[3]
        progress = freePlaced(progress.tryPlace(freeA, Vec2(0.2, 0.9)))
        progress = freePlaced(progress.tryPlace(freeB, Vec2(1.8, 0.1)))
        assertEquals(2, progress.remainingPieceIds.size)
        val targets = progress.magnetTargetPieceIds()
        assertEquals(3, targets.size)
        assertEquals(progress.remainingPieceIds, targets.take(2))
        assertTrue(targets[2] == freeA || targets[2] == freeB)
    }

    @Test
    fun `magnet solves only what remains and can complete the puzzle`() {
        var progress = PuzzleProgress.start(config(rows = 2, columns = 2))
        progress = progress.autoPlace(0)
        progress = progress.autoPlace(1)
        // Only 2 unplaced remain: magnet solves those 2, no more.
        val targets = progress.magnetTargetPieceIds()
        assertEquals(2, targets.size)
        for (pieceId in targets) progress = progress.autoPlace(pieceId)
        assertTrue(progress.isComplete)
        assertEquals(SessionStatus.COMPLETED, progress.status)
        assertEquals(4, progress.placedPieceIds.size)
        // Completed puzzle: no targets, autoPlace is a no-op (awards once).
        assertTrue(progress.magnetTargetPieceIds().isEmpty())
        assertEquals(progress, progress.autoPlace(0))
    }

    @Test
    fun `magnet auto place locks counts and clears free position`() {
        var progress = PuzzleProgress.start(config())
        val piece = progress.trayOrder.first()
        progress = freePlaced(progress.tryPlace(piece, Vec2(0.4, 1.6)))
        assertTrue(piece in progress.freePositions)
        val locked = progress.autoPlace(piece)
        assertTrue(piece in locked.placedPieceIds)
        assertTrue(piece !in locked.freePositions)
        assertEquals(1, locked.placedPieceIds.size)
        // Re-placing a locked piece changes nothing.
        assertEquals(locked, locked.autoPlace(piece))
    }
}
