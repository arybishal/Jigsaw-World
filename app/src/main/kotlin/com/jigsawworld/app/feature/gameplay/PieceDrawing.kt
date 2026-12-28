package com.jigsawworld.app.feature.gameplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Path
import com.jigsawworld.gameengine.geometry.PuzzleGeometry
import com.jigsawworld.gameengine.geometry.PathCommand
import com.jigsawworld.gameengine.geometry.PieceGeometry
import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.geometry.samplePoints
import kotlin.math.max
import kotlin.math.min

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

/**
 * Allowed range (min to max, in cell space) for a free piece's stored
 * top-left, so the whole outline — tabs included — stays inside the board.
 * Intersected with the plain cell range the engine invariant requires, so a
 * piece whose outline starts inside its cell (a blank side) still cannot be
 * stored outside the board cells.
 */
fun PieceBounds.freePositionRange(
    piece: PieceGeometry,
    columns: Int,
    rows: Int,
): Pair<Vec2, Vec2> {
    val overhangLeft = minX - piece.piece.column
    val overhangTop = minY - piece.piece.row
    val overhangRight = maxX - piece.piece.column
    val overhangBottom = maxY - piece.piece.row
    val minPosX = max(0.0, -overhangLeft)
    val minPosY = max(0.0, -overhangTop)
    val maxPosX = max(minPosX, min((columns - 1).toDouble(), columns - overhangRight))
    val maxPosY = max(minPosY, min((rows - 1).toDouble(), rows - overhangBottom))
    return Vec2(minPosX, minPosY) to Vec2(maxPosX, maxPosY)
}

/** Clamps a stored free position into [freePositionRange]. */
fun PieceBounds.clampFreePosition(
    piece: PieceGeometry,
    columns: Int,
    rows: Int,
    position: Vec2,
): Vec2 {
    val (minPos, maxPos) = freePositionRange(piece, columns, rows)
    return Vec2(
        position.x.coerceIn(minPos.x, maxPos.x),
        position.y.coerceIn(minPos.y, maxPos.y),
    )
}

/**
 * Stored top-left for a drop whose outline-bounds centre landed at
 * [centreCells] (board cell space). Uses the real bounds width/height, not
 * the square max dimension, so the piece stays exactly where it was dropped
 * and lines up with the locked rendering on a perfect match.
 */
fun PieceBounds.dropPositionForCentre(
    piece: PieceGeometry,
    centreCells: Vec2,
): Vec2 = Vec2(
    centreCells.x - width / 2.0 - (minX - piece.piece.column),
    centreCells.y - height / 2.0 - (minY - piece.piece.row),
)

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

/**
 * True when [point] (cell space, in the piece's own target coordinates) lies
 * inside the piece silhouette — tabs included, blanks excluded. Used for
 * board hit-testing so a transparent corner of one piece never blocks the
 * visible piece underneath it.
 */
fun PieceGeometry.containsCellPoint(point: Vec2): Boolean {
    val polygon = outline.samplePoints(stepsPerCurve = 8)
    var inside = false
    var previous = polygon.last()
    for (current in polygon) {
        val crosses = (current.y > point.y) != (previous.y > point.y)
        if (crosses) {
            val xAtY = current.x +
                (point.y - current.y) * (previous.x - current.x) / (previous.y - current.y)
            if (point.x < xAtY) inside = !inside
        }
        previous = current
    }
    return inside
}

/**
 * Grab offset in cell units: how far from the piece's outline-bounds centre
 * the finger took hold, measured in cells so it stays correct when the piece
 * changes scale (tray size -> board cell size). The point under the finger
 * then stays under the finger for the whole drag, with no jump on pickup.
 */
fun grabOffsetCells(downPx: Offset, centrePx: Offset, cellPx: Float): Offset =
    if (cellPx <= 0f) Offset.Zero
    else Offset((downPx.x - centrePx.x) / cellPx, (downPx.y - centrePx.y) / cellPx)

/** What a tray touch that has moved [total] px from its start should become. */
enum class TrayGesture { UNDECIDED, PICK_UP, SCROLL }

/**
 * Tray gesture disambiguation. Picking a piece up must be easy: any clearly
 * upward move (even diagonal) or any mostly-vertical move past a low
 * threshold picks the piece up. Only a clearly horizontal swipe yields to
 * tray scrolling. The old rule rejected every diagonal start as a scroll,
 * which made pieces feel stuck in the tray.
 */
fun trayGestureDecision(total: Offset, touchSlopPx: Float): TrayGesture {
    val ax = kotlin.math.abs(total.x)
    val ay = kotlin.math.abs(total.y)
    val pickupThreshold = touchSlopPx * 0.6f
    return when {
        // Upward diagonal: the natural "drag it out of the tray" motion.
        total.y < -pickupThreshold && ay >= ax * 0.5f -> TrayGesture.PICK_UP
        // Mostly vertical either way past the slop.
        ay > touchSlopPx && ay > ax -> TrayGesture.PICK_UP
        // Clearly horizontal: let the tray scroll.
        ax > touchSlopPx * 1.2f && ax > ay * 2f -> TrayGesture.SCROLL
        else -> TrayGesture.UNDECIDED
    }
}

/**
 * Centre-crop rectangle of an image to a target aspect (columns/rows), so a
 * square tier grid (8x8..20x20) on a 4:3 photo fills the square board with
 * square cells and no stretching. Every board/piece/ghost draw uses the
 * same crop, so pieces always line up with the locked image.
 */
data class ImageCrop(val srcOffset: IntOffset, val srcSize: IntSize)

fun centerCrop(imageWidth: Int, imageHeight: Int, targetAspect: Float): ImageCrop {
    if (imageWidth <= 0 || imageHeight <= 0 || targetAspect <= 0f) {
        return ImageCrop(IntOffset.Zero, IntSize(max(1, imageWidth), max(1, imageHeight)))
    }
    val imageAspect = imageWidth.toFloat() / imageHeight.toFloat()
    return if (imageAspect > targetAspect) {
        val width = (imageHeight * targetAspect).toInt().coerceIn(1, imageWidth)
        ImageCrop(IntOffset((imageWidth - width) / 2, 0), IntSize(width, imageHeight))
    } else {
        val height = (imageWidth / targetAspect).toInt().coerceIn(1, imageHeight)
        ImageCrop(IntOffset(0, (imageHeight - height) / 2), IntSize(imageWidth, height))
    }
}
