package com.jigsawworld.gameengine.image

import com.jigsawworld.gameengine.geometry.Piece
import com.jigsawworld.gameengine.grid.Grid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSegmentationTest {

    @Test
    fun `middle piece samples its cell plus bleed`() {
        val grid = Grid(rows = 3, columns = 4)
        val rect = ImageSegmentation.sourcePixelRect(Piece(5, row = 1, column = 1), grid, 1600, 1200, bleedCells = 0.12)
        // cell is 400 x 400, bleed is 48 px
        assertEquals(352, rect.left)
        assertEquals(352, rect.top)
        assertEquals(848, rect.right)
        assertEquals(848, rect.bottom)
        assertEquals(496, rect.width)
        assertEquals(496, rect.height)
    }

    @Test
    fun `corner piece is clipped to the image`() {
        val grid = Grid(rows = 3, columns = 4)
        val rect = ImageSegmentation.sourcePixelRect(Piece(0, 0, 0), grid, 1600, 1200)
        assertEquals(0, rect.left)
        assertEquals(0, rect.top)
        assertEquals(448, rect.right)
        assertEquals(448, rect.bottom)
    }

    @Test
    fun `bottom right piece is clipped to the image edge`() {
        val grid = Grid(rows = 3, columns = 4)
        val rect = ImageSegmentation.sourcePixelRect(Piece(11, 2, 3), grid, 1600, 1200)
        assertEquals(1600, rect.right)
        assertEquals(1200, rect.bottom)
        assertEquals(1152, rect.left)
        assertEquals(752, rect.top)
    }

    @Test
    fun `every piece rect is valid and inside the image`() {
        val grid = Grid(rows = 4, columns = 4)
        for (id in 0 until 16) {
            val rect = ImageSegmentation.sourcePixelRect(Piece(id, id / 4, id % 4), grid, 1024, 768)
            assertTrue(rect.width > 0 && rect.height > 0)
            assertTrue(rect.left >= 0 && rect.top >= 0)
            assertTrue(rect.right <= 1024 && rect.bottom <= 768)
        }
    }

    @Test
    fun `zero bleed gives exact cell regions`() {
        val grid = Grid(rows = 2, columns = 2)
        val rect = ImageSegmentation.sourcePixelRect(Piece(3, 1, 1), grid, 100, 100, bleedCells = 0.0)
        assertEquals(50, rect.left)
        assertEquals(50, rect.top)
        assertEquals(100, rect.right)
        assertEquals(100, rect.bottom)
    }
}
