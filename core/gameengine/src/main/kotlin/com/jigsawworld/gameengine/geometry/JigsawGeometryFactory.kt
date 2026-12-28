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

    // Every internal edge draws each of these independently from its own
    // seeded stream: tab position, depth (size), head width, neck width and
    // neck length all differ edge to edge, so every piece shape is unique.
    private const val CENTER_MIN = 0.35
    private const val CENTER_MAX = 0.65
    private const val LEAN_RANGE = 0.04
    private const val DEPTH_MIN = 0.25
    private const val DEPTH_MAX = 0.35
    private const val HEAD_HALF_MIN = 0.105
    private const val HEAD_HALF_MAX = 0.165
    private const val NECK_HALF_MIN = 0.035
    private const val NECK_HALF_MAX = 0.075
    private const val NECK_LENGTH_MIN = 0.030
    private const val NECK_LENGTH_MAX = 0.075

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
        fun range(min: Double, max: Double): Double = min + rng.nextDouble() * (max - min)
        val type = if (rng.nextDouble() < 0.5) EdgeType.TAB else EdgeType.BLANK
        val profile = EdgeProfile(
            center = range(CENTER_MIN, CENTER_MAX) +
                (rng.nextDouble() * 2.0 - 1.0) * LEAN_RANGE,
            depth = range(DEPTH_MIN, DEPTH_MAX),
            headHalfWidth = range(HEAD_HALF_MIN, HEAD_HALF_MAX),
            neckHalfWidth = range(NECK_HALF_MIN, NECK_HALF_MAX),
            neckLength = range(NECK_LENGTH_MIN, NECK_LENGTH_MAX),
        )

        val frame = frameOf(key)
        val sign = if (type == EdgeType.TAB) 1.0 else -1.0
        val commands = buildProfile(frame, profile, sign)
        return EdgeShape(key = key, type = type, commands = commands, profile = profile)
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
    private fun buildProfile(frame: Frame, profile: EdgeProfile, sign: Double): List<PathCommand> {
        val neckCenter = profile.center
        val neckHalf = profile.neckHalfWidth
        // Elliptical head: width along the edge and height outward vary
        // independently (headHalfWidth vs depth/neckLength).
        val headRadiusU = profile.headHalfWidth
        val headRadiusV = (profile.depth - profile.neckLength) / 2.0
        val centerV = profile.neckLength + headRadiusV
        val topV = profile.depth

        fun world(u: Double, v: Double): Vec2 =
            frame.start + frame.direction * u + frame.normal * (v * sign)

        val commands = mutableListOf<PathCommand>()
        commands += PathCommand.MoveTo(world(0.0, 0.0))
        commands += PathCommand.LineTo(world(neckCenter - neckHalf, 0.0))
        commands += PathCommand.CubicTo(
            world(neckCenter - neckHalf, centerV * 0.35),
            world(neckCenter - headRadiusU * 1.12, centerV * 0.72),
            world(neckCenter - headRadiusU, centerV),
        )

        // Head: half circle from the left tangent point, over the top, to the right one.
        // The arc runs clockwise in (u, v), so the tangent controls use a negative sweep.
        val arcSteps = 2
        val sweepPerStep = -PI / arcSteps
        var previous = Vec2(neckCenter - headRadiusU, centerV)
        for (step in 1..arcSteps) {
            val startAngle = PI + (step - 1) * sweepPerStep
            val endAngle = startAngle + sweepPerStep
            val third = sweepPerStep / 3.0
            val c1U = neckCenter + headRadiusU * cos(startAngle) -
                headRadiusU * sin(startAngle) * third
            val c1V = centerV + headRadiusV * sin(startAngle) +
                headRadiusV * cos(startAngle) * third
            val c2U = neckCenter + headRadiusU * cos(endAngle) +
                headRadiusU * sin(endAngle) * third
            val c2V = centerV + headRadiusV * sin(endAngle) -
                headRadiusV * cos(endAngle) * third
            val endU = neckCenter + headRadiusU * cos(endAngle)
            val endV = centerV + headRadiusV * sin(endAngle)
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
            world(neckCenter + headRadiusU * 1.12, centerV * 0.72),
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
