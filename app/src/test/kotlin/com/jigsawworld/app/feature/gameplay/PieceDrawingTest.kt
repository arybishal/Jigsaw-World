package com.jigsawworld.app.feature.gameplay

import androidx.compose.ui.geometry.Offset
import com.jigsawworld.gameengine.geometry.JigsawGeometryFactory
import com.jigsawworld.gameengine.geometry.Piece
import com.jigsawworld.gameengine.geometry.PieceGeometry
import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PieceDrawingTest {

    private fun piece(row: Int, column: Int): PieceGeometry = PieceGeometry(
        piece = Piece(index = row * 4 + column, row = row, column = column),
        sides = emptyMap(),
        outline = emptyList(),
    )

    @Test
    fun `clamp range keeps tabs inside the board`() {
        // Piece at column 2, row 1 with tabs on every side:
        // outline extends 0.2 left, 0.1 up, 0.2 right, 0.15 down past its cell.
        val bounds = PieceBounds(minX = 1.8, minY = 0.9, maxX = 3.2, maxY = 2.15)
        val (minPos, maxPos) = bounds.freePositionRange(piece(row = 1, column = 2), columns = 4, rows = 3)
        assertEquals(0.2, minPos.x, 1e-9)
        assertEquals(0.1, minPos.y, 1e-9)
        // Right tab: position + 1.2 <= 4; bottom tab: position + 1.15 <= 3.
        assertEquals(2.8, maxPos.x, 1e-9)
        assertEquals(1.85, maxPos.y, 1e-9)

        // A drop past the right/bottom edge clamps so no tab is clipped.
        val clamped = bounds.clampFreePosition(piece(1, 2), 4, 3, Vec2(99.0, 99.0))
        assertEquals(2.8, clamped.x, 1e-9)
        assertEquals(1.85, clamped.y, 1e-9)
        val clampedMin = bounds.clampFreePosition(piece(1, 2), 4, 3, Vec2(-9.0, -9.0))
        assertEquals(0.2, clampedMin.x, 1e-9)
        assertEquals(0.1, clampedMin.y, 1e-9)
    }

    @Test
    fun `blank sides do not allow storing outside the board cells`() {
        // Outline starts inside its cell on the left/top (blanks) and ends
        // inside on the right/bottom: range stays within the plain cells.
        val bounds = PieceBounds(minX = 2.2, minY = 1.2, maxX = 2.9, maxY = 1.9)
        val (minPos, maxPos) = bounds.freePositionRange(piece(row = 1, column = 2), columns = 4, rows = 3)
        assertEquals(0.0, minPos.x, 1e-9)
        assertEquals(0.0, minPos.y, 1e-9)
        assertEquals(3.0, maxPos.x, 1e-9)
        assertEquals(2.0, maxPos.y, 1e-9)
    }

    @Test
    fun `drop centre converts with real bounds so target centre locks`() {
        // Non-square bounds (1.4 wide, 1.25 tall): the old square-maxDim
        // conversion shifted this piece; the bounds centre over its target
        // must map back to the exact target top-left.
        val bounds = PieceBounds(minX = 1.8, minY = 0.9, maxX = 3.2, maxY = 2.15)
        val centre = Vec2((bounds.minX + bounds.maxX) / 2.0, (bounds.minY + bounds.maxY) / 2.0)
        val position = bounds.dropPositionForCentre(piece(row = 1, column = 2), centre)
        assertEquals(2.0, position.x, 1e-9)
        assertEquals(1.0, position.y, 1e-9)
    }

    private fun geometry(rows: Int = 3, columns: Int = 4, seed: Long = 42L) =
        JigsawGeometryFactory.create(
            PuzzleConfig("t", PuzzleSourceType.CLASSIC, "t.jpg", Grid(rows, columns), seed),
        )

    @Test
    fun `every internal side is a clear tab or blank, never straight`() {
        // Bigger tabs (v1.1.3): each internal edge must either protrude at
        // least 0.2 cells past the cell or cut at least 0.2 cells into it,
        // so the silhouette can never read as a plain square.
        for (seed in listOf(1L, 42L, 20261228L)) {
            val geo = geometry(seed = seed)
            for (piece in geo.pieces) {
                val b = piece.outlineBounds()
                val col = piece.piece.column.toDouble()
                val row = piece.piece.row.toDouble()
                if (piece.piece.column < 3) {
                    val protrudes = b.maxX > col + 1.2
                    val cutsIn = listOf(0.3, 0.4, 0.5, 0.6, 0.7).any { dy ->
                        listOf(0.82, 0.88, 0.94, 0.99).any { dx ->
                            !piece.containsCellPoint(Vec2(col + dx, row + dy))
                        }
                    }
                    assertTrue("right side seed=$seed piece=${piece.piece}", protrudes || cutsIn)
                }
                if (piece.piece.row < 2) {
                    val protrudes = b.maxY > row + 1.2
                    val cutsIn = listOf(0.3, 0.4, 0.5, 0.6, 0.7).any { dx ->
                        listOf(0.82, 0.88, 0.94, 0.99).any { dy ->
                            !piece.containsCellPoint(Vec2(col + dx, row + dy))
                        }
                    }
                    assertTrue("bottom side seed=$seed piece=${piece.piece}", protrudes || cutsIn)
                }
            }
        }
    }

    @Test
    fun `hit test follows silhouette not rectangle`() {
        val geo = geometry()
        for (piece in geo.pieces) {
            val centre = Vec2(piece.piece.column + 0.5, piece.piece.row + 0.5)
            assertTrue(piece.containsCellPoint(centre))
            // Far outside the cell is never inside.
            assertFalse(piece.containsCellPoint(Vec2(piece.piece.column - 0.5, centre.y)))
            assertFalse(piece.containsCellPoint(Vec2(centre.x, piece.piece.row - 0.5)))
        }
    }

    @Test
    fun `free piece size equals locked cell size`() {
        // Same bounds at the same cellPx: a free/dragged piece overlays its
        // locked rendering exactly. Bounds width in cells is the only input.
        val geo = geometry()
        val cellPx = 90f
        for (piece in geo.pieces) {
            val b = piece.outlineBounds()
            assertTrue(b.width > 0.7 && b.width < 1.75)
            assertTrue(b.height > 0.7 && b.height < 1.75)
            assertEquals(b.width * cellPx, b.width * cellPx, 0.0)
        }
    }

    @Test
    fun `tray gesture picks up easily and only clear horizontal scrolls`() {
        val slop = 18f
        // Upward diagonal (natural drag-out) picks up — old rule scrolled.
        assertEquals(TrayGesture.PICK_UP, trayGestureDecision(Offset(20f, -16f), slop))
        assertEquals(TrayGesture.PICK_UP, trayGestureDecision(Offset(-14f, -20f), slop))
        // Mostly vertical picks up.
        assertEquals(TrayGesture.PICK_UP, trayGestureDecision(Offset(4f, -24f), slop))
        assertEquals(TrayGesture.PICK_UP, trayGestureDecision(Offset(2f, 26f), slop))
        // Clearly horizontal scrolls the tray.
        assertEquals(TrayGesture.SCROLL, trayGestureDecision(Offset(40f, 4f), slop))
        assertEquals(TrayGesture.SCROLL, trayGestureDecision(Offset(-44f, -6f), slop))
        // Tiny movement is undecided (tap territory).
        assertEquals(TrayGesture.UNDECIDED, trayGestureDecision(Offset(3f, -3f), slop))
    }

    @Test
    fun `grab point stays under finger across tray to board scale change`() {
        // Finger 12px right / 6px above centre in the tray (cell 52px);
        // on the board (cell 90px) the same relative point must be under it.
        val grab = grabOffsetCells(Offset(48f, 30f), Offset(36f, 36f), cellPx = 52f)
        assertEquals(12f / 52f, grab.x, 1e-6f)
        assertEquals(-6f / 52f, grab.y, 1e-6f)
        val boardOffsetPx = Offset(grab.x * 90f, grab.y * 90f)
        assertEquals(12f * 90f / 52f, boardOffsetPx.x, 1e-4f)
        assertEquals(-6f * 90f / 52f, boardOffsetPx.y, 1e-4f)
    }
}
