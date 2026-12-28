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
            // Tabs may stick out by up to ~1.32 x tab size (0.26), so 0.36 is the guard.
            val expanded = Rect(
                piece.piece.bounds.left - 0.36,
                piece.piece.bounds.top - 0.36,
                piece.piece.bounds.right + 0.36,
                piece.piece.bounds.bottom + 0.36,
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

    @Test
    fun `no two pieces in a puzzle share the identical shape`() {
        for (seed in listOf(1L, 42L, 20261228L, -987654321L)) {
            val geometry = JigsawGeometryFactory.create(config(rows = 12, columns = 12, seed = seed))
            assertEquals(144, geometry.pieces.size)
            // Shape signature: outline sampled relative to the piece's own
            // cell origin, so position cannot hide an identical shape.
            val signatures = geometry.pieces.map { piece ->
                piece.outline.samplePoints(stepsPerCurve = 4).joinToString(";") { point ->
                    val x = point.x - piece.piece.column
                    val y = point.y - piece.piece.row
                    "${(x * 1e6).toLong()},${(y * 1e6).toLong()}"
                }
            }
            assertEquals(
                "seed=$seed has duplicate piece shapes",
                signatures.size,
                signatures.toSet().size,
            )
            // Every edge profile is likewise unique.
            val profiles = geometry.edges.values.map { it.profile }
            assertTrue(profiles.all { it != null })
            assertEquals(profiles.size, profiles.toSet().size)
        }
    }

    @Test
    fun `edge profile parameters vary across edges`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 10, columns = 12, seed = 7L))
        val profiles = geometry.edges.values.mapNotNull { it.profile }
        assertTrue(profiles.size > 100)
        fun spread(values: List<Double>): Double = values.max() - values.min()
        assertTrue("centers vary", spread(profiles.map { it.center }) > 0.15)
        assertTrue("depths vary", spread(profiles.map { it.depth }) > 0.05)
        assertTrue("head widths vary", spread(profiles.map { it.headHalfWidth }) > 0.03)
        assertTrue("neck widths vary", spread(profiles.map { it.neckHalfWidth }) > 0.02)
        assertTrue("neck lengths vary", spread(profiles.map { it.neckLength }) > 0.02)
        for (profile in profiles) {
            assertTrue(profile.center in 0.30..0.70)
            assertTrue(profile.depth in 0.24..0.36)
            assertTrue(profile.headHalfWidth > profile.neckHalfWidth)
            // Head never crosses the edge ends.
            assertTrue(profile.center - profile.headHalfWidth > 0.05)
            assertTrue(profile.center + profile.headHalfWidth < 0.95)
        }
    }

    @Test
    fun `outer border edges stay flat`() {
        val geometry = JigsawGeometryFactory.create(config(rows = 5, columns = 6, seed = 13L))
        for (piece in geometry.pieces) {
            val row = piece.piece.row
            val column = piece.piece.column
            if (row == 0) assertFlat(piece.sides.getValue(PieceSide.TOP))
            if (row == 4) assertFlat(piece.sides.getValue(PieceSide.BOTTOM))
            if (column == 0) assertFlat(piece.sides.getValue(PieceSide.LEFT))
            if (column == 5) assertFlat(piece.sides.getValue(PieceSide.RIGHT))
        }
    }

    private fun assertFlat(path: List<PathCommand>) {
        assertEquals(2, path.size)
        assertTrue(path[0] is PathCommand.MoveTo)
        assertTrue(path[1] is PathCommand.LineTo)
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
