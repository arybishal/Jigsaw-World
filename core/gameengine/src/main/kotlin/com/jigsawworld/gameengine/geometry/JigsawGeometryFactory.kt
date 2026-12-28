package com.jigsawworld.gameengine.geometry

import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.random.SplitMix64
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Builds true interlocking tab/blank jigsaw geometry (GAME_ENGINE.md section 4).
 *
 * Each internal edge is generated once in world/cell space. The piece that owns
 * the edge walks it forward; the neighbour walks the same commands in reverse.
 * That makes neighbouring curves exactly complementary: no gaps, no overlaps.
 */
object JigsawGeometryFactory {

    private const val TAB_OFFSET_MIN = 0.35
    private const val TAB_OFFSET_MAX = 0.65
    private const val TAB_SIZE_MIN = 0.16
    private const val TAB_SIZE_MAX = 0.22
    private const val LEAN_RANGE = 0.06
    private const val ARC_K = 0.5522847498307936 // cubic approximation of a quarter circle

    fun create(config: PuzzleConfig): PuzzleGeometry {
        val rows = config.grid.rows
        val columns = config.grid.columns

        val edges = LinkedHashMap<EdgeKey, EdgeShape>()
        for (row in 0 until rows) {
            for (column in 0 until columns - 1) {
                val key = EdgeKey(row, column, EdgeOrientation.VERTICAL)
                edges[key] = buildEdge(config, key)
            }
        }
        for (row in 0 until rows - 1) {
            for (column in 0 until columns) {
                val key = EdgeKey(row, column, EdgeOrientation.HORIZONTAL)
                edges[key] = buildEdge(config, key)
            }
        }

        val pieces = ArrayList<PieceGeometry>(config.grid.pieceCount)
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                pieces += buildPiece(row, column, rows, columns, edges)
            }
        }
        return PuzzleGeometry(config = config, pieces = pieces, edges = edges)
    }

    private fun buildEdge(config: PuzzleConfig, key: EdgeKey): EdgeShape {
        val rng = SplitMix64(mixSeed(config.seed, key))
        val type = if (rng.nextDouble() < 0.5) EdgeType.TAB else EdgeType.BLANK
        val offset = TAB_OFFSET_MIN + rng.nextDouble() * (TAB_OFFSET_MAX - TAB_OFFSET_MIN)
        val size = TAB_SIZE_MIN + rng.nextDouble() * (TAB_SIZE_MAX - TAB_SIZE_MIN)
        val lean = (rng.nextDouble() * 2.0 - 1.0) * LEAN_RANGE

        val frame = frameOf(key)
        val sign = if (type == EdgeType.TAB) 1.0 else -1.0
        val commands = buildProfile(frame, offset + lean, size, sign)
        return EdgeShape(key = key, type = type, commands = commands)
    }

    private data class Frame(val start: Vec2, val direction: Vec2, val normal: Vec2)

    private fun frameOf(key: EdgeKey): Frame = when (key.orientation) {
        EdgeOrientation.VERTICAL -> Frame(
            start = Vec2(key.column + 1.0, key.row.toDouble()),
            direction = Vec2(0.0, 1.0),
            normal = Vec2(1.0, 0.0),
        )
        EdgeOrientation.HORIZONTAL -> Frame(
            start = Vec2(key.column + 1.0, key.row + 1.0),
            direction = Vec2(-1.0, 0.0),
            normal = Vec2(0.0, 1.0),
        )
    }

    /**
     * Builds the tab profile in local (u, v) space and maps it to cell space.
     * u runs along the edge, v points outward from the owning piece.
     */
    private fun buildProfile(frame: Frame, neckCenter: Double, size: Double, sign: Double): List<PathCommand> {
        val neckHalf = size * 0.32
        val headRadius = size * 0.50
        val neckLength = size * 0.30
        val centerV = neckLength + headRadius
        val topV = centerV + headRadius

        fun world(u: Double, v: Double): Vec2 =
            frame.start + frame.direction * u + frame.normal * (v * sign)

        val commands = mutableListOf<PathCommand>()
        commands += PathCommand.MoveTo(world(0.0, 0.0))
        commands += PathCommand.LineTo(world(neckCenter - neckHalf, 0.0))
        commands += PathCommand.CubicTo(
            world(neckCenter - neckHalf, centerV * 0.35),
            world(neckCenter - headRadius * 1.12, centerV * 0.72),
            world(neckCenter - headRadius, centerV),
        )

        // Head: half circle from the left tangent point, over the top, to the right one.
        // The arc runs clockwise in (u, v), so the tangent controls use a negative sweep.
        val arcSteps = 2
        val sweepPerStep = -PI / arcSteps
        var previous = Vec2(neckCenter - headRadius, centerV)
        for (step in 1..arcSteps) {
            val startAngle = PI + (step - 1) * sweepPerStep
            val endAngle = startAngle + sweepPerStep
            val third = sweepPerStep / 3.0
            val c1U = neckCenter + headRadius * (cos(startAngle) - sin(startAngle) * third)
            val c1V = centerV + headRadius * (sin(startAngle) + cos(startAngle) * third)
            val c2U = neckCenter + headRadius * (cos(endAngle) + sin(endAngle) * third)
            val c2V = centerV + headRadius * (sin(endAngle) - cos(endAngle) * third)
            val endU = neckCenter + headRadius * cos(endAngle)
            val endV = centerV + headRadius * sin(endAngle)
            commands += PathCommand.CubicTo(
                world(c1U, c1V),
                world(c2U, c2V),
                world(endU, endV),
            )
            previous = Vec2(endU, endV)
        }
        check(previous.y <= topV + 1e-9) { "tab head exceeded the profile bounds" }
        check(previous.y >= centerV - 1e-9) { "tab head went inward by mistake" }

        commands += PathCommand.CubicTo(
            world(neckCenter + headRadius * 1.12, centerV * 0.72),
            world(neckCenter + neckHalf, centerV * 0.35),
            world(neckCenter + neckHalf, 0.0),
        )
        commands += PathCommand.LineTo(world(1.0, 0.0))
        return commands
    }

    private fun buildPiece(
        row: Int,
        column: Int,
        rows: Int,
        columns: Int,
        edges: Map<EdgeKey, EdgeShape>,
    ): PieceGeometry {
        val index = row * columns + column
        val piece = Piece(index = index, row = row, column = column)

        val top = if (row == 0) {
            straight(Vec2(column.toDouble(), row.toDouble()), Vec2(column + 1.0, row.toDouble()))
        } else {
            edges.getValue(EdgeKey(row - 1, column, EdgeOrientation.HORIZONTAL)).commands.reverseOpenPath()
        }
        val right = if (column == columns - 1) {
            straight(Vec2(column + 1.0, row.toDouble()), Vec2(column + 1.0, row + 1.0))
        } else {
            edges.getValue(EdgeKey(row, column, EdgeOrientation.VERTICAL)).commands
        }
        val bottom = if (row == rows - 1) {
            straight(Vec2(column + 1.0, row + 1.0), Vec2(column.toDouble(), row + 1.0))
        } else {
            edges.getValue(EdgeKey(row, column, EdgeOrientation.HORIZONTAL)).commands
        }
        val left = if (column == 0) {
            straight(Vec2(column.toDouble(), row + 1.0), Vec2(column.toDouble(), row.toDouble()))
        } else {
            edges.getValue(EdgeKey(row, column - 1, EdgeOrientation.VERTICAL)).commands.reverseOpenPath()
        }

        val sides = linkedMapOf(
            PieceSide.TOP to top,
            PieceSide.RIGHT to right,
            PieceSide.BOTTOM to bottom,
            PieceSide.LEFT to left,
        )

        val outline = mutableListOf<PathCommand>()
        outline += top
        outline += right.drop(1)
        outline += bottom.drop(1)
        outline += left.drop(1)
        outline += PathCommand.Close

        return PieceGeometry(piece = piece, sides = sides, outline = outline)
    }

    private fun straight(from: Vec2, to: Vec2): List<PathCommand> =
        listOf(PathCommand.MoveTo(from), PathCommand.LineTo(to))

    private fun mixSeed(seed: Long, key: EdgeKey): Long {
        var mixed = seed
        mixed = mixed * 31 + key.row
        mixed = mixed * 31 + key.column
        mixed = mixed * 31 + key.orientation.ordinal
        return mixed
    }
}
