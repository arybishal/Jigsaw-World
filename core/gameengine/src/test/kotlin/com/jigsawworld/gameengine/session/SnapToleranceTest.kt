package com.jigsawworld.gameengine.session

import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapToleranceTest {

    private fun config(rows: Int = 3, columns: Int = 3): PuzzleConfig = PuzzleConfig(
        puzzleId = "tolerance-test",
        sourceType = PuzzleSourceType.CLASSIC,
        imageRef = "level.jpg",
        grid = Grid(rows, columns),
        seed = 7L,
    )

    private fun rejected(outcome: PlacementOutcome): DropRejection {
        assertTrue("expected Rejected, got $outcome", outcome is PlacementOutcome.Rejected)
        return (outcome as PlacementOutcome.Rejected).reason
    }

    @Test
    fun `big cells keep the base tolerance`() {
        assertEquals(
            SnapTolerance.BASE_CELLS,
            SnapTolerance.cellsFor(cellSizePx = 100f, minPointerPx = 12f),
            1e-9,
        )
    }

    @Test
    fun `small cells keep the minimum finger distance`() {
        assertEquals(0.4, SnapTolerance.cellsFor(cellSizePx = 30f, minPointerPx = 12f), 1e-6)
    }

    @Test
    fun `tolerance never passes the cap`() {
        assertEquals(
            SnapTolerance.MAX_CELLS,
            SnapTolerance.cellsFor(cellSizePx = 10f, minPointerPx = 12f),
            1e-9,
        )
    }

    @Test
    fun `a zero cell size falls back to the base tolerance`() {
        assertEquals(
            SnapTolerance.BASE_CELLS,
            SnapTolerance.cellsFor(cellSizePx = 0f, minPointerPx = 12f),
            1e-9,
        )
    }

    @Test
    fun `a wider tolerance accepts a drop that the base box rejects`() {
        val start = PuzzleProgress.start(config())
        val piece = 4 // row 1, column 1
        val offset = Vec2(1.0 + 0.44, 1.0)
        assertEquals(
            DropRejection.TOO_FAR_FROM_TARGET,
            rejected(start.tryPlace(piece, offset)),
        )
        val wider = start.tryPlace(piece, offset, toleranceCells = 0.45)
        assertTrue("expected Accepted, got $wider", wider is PlacementOutcome.Accepted)
    }

    @Test
    fun `a tolerance above the cap is clamped`() {
        val start = PuzzleProgress.start(config())
        val piece = 4
        assertEquals(
            DropRejection.TOO_FAR_FROM_TARGET,
            rejected(start.tryPlace(piece, Vec2(1.0 + 0.46, 1.0), toleranceCells = 0.9)),
        )
    }

    @Test
    fun `a wide tolerance still cannot place on another cell`() {
        val start = PuzzleProgress.start(config())
        assertEquals(
            DropRejection.TOO_FAR_FROM_TARGET,
            rejected(start.tryPlace(pieceId = 0, Vec2(1.0, 1.0), toleranceCells = 0.45)),
        )
    }
}
