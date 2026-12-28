package com.jigsawworld.gameengine.geometry

import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeometryComplementarityTest {

    private fun config(rows: Int, columns: Int, seed: Long): PuzzleConfig = PuzzleConfig(
        puzzleId = "test-$rows-$columns",
        sourceType = PuzzleSourceType.CUSTOM,
        imageRef = "test.webp",
        grid = Grid(rows, columns),
        seed = seed,
    )

    @Test
    fun `vertical neighbours share exactly complementary edges`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 3, columns = 4, seed = 42L))
        for (row in 0 until 3) {
            for (column in 0 until 3) {
                val left = geometry.pieceAt(row, column)
                val right = geometry.pieceAt(row, column + 1)
                assertComplementary(
                    left.sides.getValue(PieceSide.RIGHT),
                    right.sides.getValue(PieceSide.LEFT),
                    "vertical edge row=$row column=$column",
                )
            }
        }
    }

    @Test
    fun `horizontal neighbours share exactly complementary edges`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 3, columns = 4, seed = 99L))
        for (row in 0 until 2) {
            for (column in 0 until 4) {
                val top = geometry.pieceAt(row, column)
                val bottom = geometry.pieceAt(row + 1, column)
                assertComplementary(
                    top.sides.getValue(PieceSide.BOTTOM),
                    bottom.sides.getValue(PieceSide.TOP),
                    "horizontal edge row=$row column=$column",
                )
            }
        }
    }

    @Test
    fun `every internal edge is a tab or a blank, never a plain straight cut`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 4, columns = 4, seed = 7L))
        assertEquals(4 * 3 + 3 * 4, geometry.edges.size)
        for (edge in geometry.edges.values) {
            assertTrue("edge ${edge.key} has no curves", edge.commands.any { it is PathCommand.CubicTo })
        }
    }

    @Test
    fun `adjacent edges swap polarity between neighbours`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 3, columns = 3, seed = 11L))
        for (row in 0 until 3) {
            for (column in 0 until 2) {
                // The right piece walks the same curve in reverse, so its side must
                // be sampled in reverse order to match.
                val rightPieceEdge = geometry.pieceAt(row, column + 1).sides.getValue(PieceSide.LEFT)
                val forward = geometry.pieceAt(row, column).sides.getValue(PieceSide.RIGHT)
                assertComplementary(forward, rightPieceEdge, "polarity row=$row column=$column")
            }
        }
    }

    @Test
    fun `piece outlines are closed and continuous`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 3, columns = 3, seed = 5L))
        for (piece in geometry.pieces) {
            val outline = piece.outline
            assertTrue(outline.first() is PathCommand.MoveTo)
            assertEquals(PathCommand.Close, outline.last())
            for (side in PieceSide.entries) {
                val path = piece.sides.getValue(side)
                assertTrue("$side of piece ${piece.piece.index} is empty", path.isNotEmpty())
                assertTrue(path.first() is PathCommand.MoveTo)
            }
            val start = (piece.outline.first() as PathCommand.MoveTo).point
            val end = piece.outline.dropLast(1).last().endPoint()
            assertTrue("outline of ${piece.piece.index} is not closed", near(start, end))
        }
    }

    @Test
    fun `tabs stay near their target cell`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 3, columns = 3, seed = 3L))
        for (piece in geometry.pieces) {
            // Tabs may stick out by up to 1.3 x tab size (0.22), so 0.30 is the guard.
            val expanded = Rect(
                piece.piece.bounds.left - 0.30,
                piece.piece.bounds.top - 0.30,
                piece.piece.bounds.right + 0.30,
                piece.piece.bounds.bottom + 0.30,
            )
            for (point in piece.outline.samplePoints(stepsPerCurve = 6)) {
                assertTrue(
                    "point $point leaves the area around piece ${piece.piece.index}",
                    expanded.contains(point, epsilon = 1e-6),
                )
            }
        }
    }

    @Test
    fun `same config and seed rebuild identical geometry`() {
        val first = JigsawGeometryFactory.create(config(3, 3, 1234L))
        val second = JigsawGeometryFactory.create(config(3, 3, 1234L))
        for (index in first.pieces.indices) {
            assertEquals(
                first.pieces[index].outline.samplePoints(),
                second.pieces[index].outline.samplePoints(),
            )
        }
    }

    @Test
    fun `different seeds give different edges`() {
        val first = JigsawGeometryFactory.create(config(3, 3, 1L))
        val second = JigsawGeometryFactory.create(config(3, 3, 2L))
        assertTrue(
            first.pieces[0].outline.samplePoints() != second.pieces[0].outline.samplePoints(),
        )
    }

    private fun assertComplementary(forwardPath: List<PathCommand>, reversedPath: List<PathCommand>, label: String) {
        val forward = forwardPath.samplePoints()
        val reversed = reversedPath.samplePoints().reversed()
        assertEquals("$label point count", forward.size, reversed.size)
        for (index in forward.indices) {
            assertTrue(
                "$label point $index differs: ${forward[index]} vs ${reversed[index]}",
                near(forward[index], reversed[index]),
            )
        }
    }

    private fun near(a: Vec2, b: Vec2): Boolean =
        abs(a.x - b.x) < 1e-9 && abs(a.y - b.y) < 1e-9
}
