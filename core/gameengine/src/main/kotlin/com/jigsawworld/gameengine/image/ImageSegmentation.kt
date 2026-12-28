package com.jigsawworld.gameengine.image

import com.jigsawworld.gameengine.geometry.Piece
import com.jigsawworld.gameengine.geometry.PixelRect
import com.jigsawworld.gameengine.grid.Grid
import kotlin.math.roundToInt

/**
 * Maps a piece to its source-image rectangle, in pixels.
 *
 * The rectangle includes a bleed margin, so a tab shows the neighbouring part
 * of the image instead of a stretched edge. The result is clipped to the image.
 */
object ImageSegmentation {

    const val DEFAULT_BLEED_CELLS = 0.12

    fun sourcePixelRect(
        piece: Piece,
        grid: Grid,
        imageWidth: Int,
        imageHeight: Int,
        bleedCells: Double = DEFAULT_BLEED_CELLS,
    ): PixelRect {
        require(imageWidth > 0 && imageHeight > 0) { "image dimensions must be positive" }
        require(bleedCells >= 0.0) { "bleed must not be negative" }

        val cellWidth = imageWidth.toDouble() / grid.columns
        val cellHeight = imageHeight.toDouble() / grid.rows

        val left = ((piece.column - bleedCells) * cellWidth).coerceIn(0.0, imageWidth.toDouble())
        val top = ((piece.row - bleedCells) * cellHeight).coerceIn(0.0, imageHeight.toDouble())
        val right = ((piece.column + 1 + bleedCells) * cellWidth).coerceIn(0.0, imageWidth.toDouble())
        val bottom = ((piece.row + 1 + bleedCells) * cellHeight).coerceIn(0.0, imageHeight.toDouble())

        return PixelRect(
            left = left.roundToInt(),
            top = top.roundToInt(),
            right = maxOf(right.roundToInt(), left.roundToInt() + 1),
            bottom = maxOf(bottom.roundToInt(), top.roundToInt() + 1),
        )
    }
}
