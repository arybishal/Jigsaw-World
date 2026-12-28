package com.jigsawworld.app.feature.gameplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.max

/**
 * Board zoom/pan for big puzzles (225/400 pieces, LEVEL-PLAN.md).
 *
 * The board is laid out at [scale] times its base size inside a clipped
 * container, offset by [pan] from the centred position. Because the layout
 * size itself grows, every existing coordinate (board origin/size in root,
 * cell size, drag overlay, Magnet targets) stays correct at any zoom with
 * no extra transform maths at the call sites.
 */
data class BoardZoom(val scale: Float = 1f, val pan: Offset = Offset.Zero) {
    val isZoomed: Boolean get() = scale > 1.01f

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 3f
        const val DOUBLE_TAP_SCALE = 2.5f
    }
}

/** Keeps the zoomed board covering the container (or centred if smaller). */
fun BoardZoom.clamped(container: Size, baseBoard: Size): BoardZoom {
    val safeScale = scale.coerceIn(BoardZoom.MIN_SCALE, BoardZoom.MAX_SCALE)
    val visualW = baseBoard.width * safeScale
    val visualH = baseBoard.height * safeScale
    val maxPanX = max(0f, (visualW - container.width) / 2f)
    val maxPanY = max(0f, (visualH - container.height) / 2f)
    return BoardZoom(
        scale = safeScale,
        pan = Offset(
            pan.x.coerceIn(-maxPanX, maxPanX),
            pan.y.coerceIn(-maxPanY, maxPanY),
        ),
    )
}

/**
 * Zooms by [zoomChange] and pans by [panChange], keeping the board point
 * under [centroid] (container coordinates) under the fingers.
 */
fun BoardZoom.transformed(
    centroid: Offset,
    panChange: Offset,
    zoomChange: Float,
    container: Size,
    baseBoard: Size,
): BoardZoom {
    if (baseBoard.width <= 0f || baseBoard.height <= 0f) return this
    val newScale = (scale * zoomChange)
        .coerceIn(BoardZoom.MIN_SCALE, BoardZoom.MAX_SCALE)
    val centre = Offset(container.width / 2f, container.height / 2f)
    val oldTopLeft = Offset(
        centre.x - baseBoard.width * scale / 2f + pan.x,
        centre.y - baseBoard.height * scale / 2f + pan.y,
    )
    val fractionX = (centroid.x - oldTopLeft.x) / (baseBoard.width * scale)
    val fractionY = (centroid.y - oldTopLeft.y) / (baseBoard.height * scale)
    val newTopLeft = Offset(
        centroid.x + panChange.x - fractionX * baseBoard.width * newScale,
        centroid.y + panChange.y - fractionY * baseBoard.height * newScale,
    )
    val newPan = Offset(
        newTopLeft.x - (centre.x - baseBoard.width * newScale / 2f),
        newTopLeft.y - (centre.y - baseBoard.height * newScale / 2f),
    )
    return BoardZoom(newScale, newPan).clamped(container, baseBoard)
}

/** Double-tap: zoom in around the tap, or back to full board if zoomed. */
fun BoardZoom.doubleTapToggle(
    tap: Offset,
    container: Size,
    baseBoard: Size,
): BoardZoom = if (isZoomed) {
    BoardZoom()
} else {
    transformed(
        centroid = tap,
        panChange = Offset.Zero,
        zoomChange = BoardZoom.DOUBLE_TAP_SCALE / scale,
        container = container,
        baseBoard = baseBoard,
    )
}
