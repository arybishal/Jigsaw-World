package com.jigsawworld.gameengine.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GridFactoryTest {

    @Test
    fun `every custom preset matches its piece count`() {
        for (count in PieceCountPresets.Custom) {
            val grid = GridFactory.forPieceCount(count, boardAspectRatio = 4.0 / 3.0)
            assertEquals("piece count for $count", count, grid.pieceCount)
        }
    }

    @Test
    fun `empty preset lists are not possible`() {
        assertTrue(PieceCountPresets.Custom.isNotEmpty())
        assertTrue(PieceCountPresets.ClassicProgression.isNotEmpty())
    }

    @Test
    fun `grid follows the image aspect ratio`() {
        val landscape = GridFactory.forPieceCount(12, boardAspectRatio = 4.0 / 3.0)
        assertEquals(Grid(rows = 3, columns = 4), landscape)

        val portrait = GridFactory.forPieceCount(12, boardAspectRatio = 3.0 / 4.0)
        assertEquals(Grid(rows = 4, columns = 3), portrait)
    }

    @Test
    fun `wide image prefers a wider grid`() {
        // 16 has no wide factor pair closer than 4x4, so use 24 pieces here.
        val grid = GridFactory.forPieceCount(24, boardAspectRatio = 16.0 / 9.0)
        assertEquals(24, grid.pieceCount)
        assertTrue("expected a landscape grid, got $grid", grid.columns > grid.rows)

        val square = GridFactory.forPieceCount(16, boardAspectRatio = 1.0)
        assertEquals(Grid(rows = 4, columns = 4), square)
    }

    @Test
    fun `factor choice is deterministic`() {
        val first = GridFactory.forPieceCount(100, 4.0 / 3.0)
        val second = GridFactory.forPieceCount(100, 4.0 / 3.0)
        assertEquals(first, second)
    }

    @Test
    fun `grid ids round trip`() {
        val grid = Grid(rows = 3, columns = 4)
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                val id = grid.pieceIdAt(row, column)
                assertEquals(row, grid.rowOf(id))
                assertEquals(column, grid.columnOf(id))
            }
        }
        assertTrue(abs(grid.aspectRatio - 4.0 / 3.0) < 1e-9)
    }
}
