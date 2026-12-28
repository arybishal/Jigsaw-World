package com.jigsawworld.app.feature.gameplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.jigsawworld.gameengine.geometry.PuzzleGeometry
import com.jigsawworld.gameengine.geometry.PathCommand
import com.jigsawworld.gameengine.geometry.PieceGeometry
import com.jigsawworld.gameengine.geometry.samplePoints
import kotlin.math.max

/** Bounding box of a piece outline, in cell units. Includes the tabs. */
data class PieceBounds(
    val minX: Double,
    val minY: Double,
    val maxX: Double,
    val maxY: Double,
) {
    val width: Double get() = maxX - minX
    val height: Double get() = maxY - minY
    val maxDim: Double get() = max(width, height)
}

fun PieceGeometry.outlineBounds(): PieceBounds {
    val points = outline.samplePoints(stepsPerCurve = 10)
    var minX = Double.MAX_VALUE
    var minY = Double.MAX_VALUE
    var maxX = -Double.MAX_VALUE
    var maxY = -Double.MAX_VALUE
    for (point in points) {
        if (point.x < minX) minX = point.x
        if (point.y < minY) minY = point.y
        if (point.x > maxX) maxX = point.x
        if (point.y > maxY) maxY = point.y
    }
    return PieceBounds(minX = minX, minY = minY, maxX = maxX, maxY = maxY)
}

/** Converts engine path commands to a Compose path, scaled from cell units to pixels. */
fun List<PathCommand>.toComposePath(cellPx: Float, offsetX: Float = 0f, offsetY: Float = 0f): Path {
    val path = Path()
    for (command in this) {
        when (command) {
            is PathCommand.MoveTo -> path.moveTo(
                command.point.x.toFloat() * cellPx + offsetX,
                command.point.y.toFloat() * cellPx + offsetY,
            )
            is PathCommand.LineTo -> path.lineTo(
                command.point.x.toFloat() * cellPx + offsetX,
                command.point.y.toFloat() * cellPx + offsetY,
            )
            is PathCommand.CubicTo -> path.cubicTo(
                command.control1.x.toFloat() * cellPx + offsetX,
                command.control1.y.toFloat() * cellPx + offsetY,
                command.control2.x.toFloat() * cellPx + offsetX,
                command.control2.y.toFloat() * cellPx + offsetY,
                command.point.x.toFloat() * cellPx + offsetX,
                command.point.y.toFloat() * cellPx + offsetY,
            )
            PathCommand.Close -> path.close()
        }
    }
    return path
}

/** Shifts a path by a pixel offset. */
fun Path.shiftedBy(dx: Float, dy: Float): Path =
    Path().also { target -> target.addPath(this, Offset(dx, dy)) }

/**
 * Caches one path that covers every placed piece, so the board draws the puzzle
 * image once instead of once per piece. The placed set only grows inside one
 * session, and a new session builds a new geometry, so the size plus the geometry
 * reference identifies the cache entry.
 */
class PlacedPathCache {
    private var geometry: PuzzleGeometry? = null
    private var cellPx = 0f
    private var placedCount = -1
    private var path: Path? = null

    fun pathFor(geometry: PuzzleGeometry, placed: Set<Int>, cellPx: Float): Path {
        val cached = path
        if (cached != null &&
            this.geometry === geometry &&
            this.cellPx == cellPx &&
            this.placedCount == placed.size
        ) {
            return cached
        }
        val built = Path()
        for (id in placed) {
            val piece = geometry.pieces.getOrNull(id) ?: continue
            built.addPath(piece.outline.toComposePath(cellPx))
        }
        this.geometry = geometry
        this.cellPx = cellPx
        this.placedCount = placed.size
        this.path = built
        return built
    }
}
