package com.jigsawworld.gameengine.geometry

/** A point in cell space. One cell is 1 x 1; the board is columns x rows. */
data class Vec2(val x: Double, val y: Double) {
    operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)
    operator fun times(scale: Double): Vec2 = Vec2(x * scale, y * scale)

    companion object {
        val Zero = Vec2(0.0, 0.0)
    }
}

/** An axis-aligned rectangle in cell space. */
data class Rect(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    init {
        require(right > left) { "right must be greater than left" }
        require(bottom > top) { "bottom must be greater than top" }
    }

    val width: Double get() = right - left
    val height: Double get() = bottom - top

    fun contains(point: Vec2, epsilon: Double = 1e-9): Boolean =
        point.x >= left - epsilon && point.x <= right + epsilon &&
            point.y >= top - epsilon && point.y <= bottom + epsilon

    fun overlapArea(other: Rect): Double {
        val w = minOf(right, other.right) - maxOf(left, other.left)
        val h = minOf(bottom, other.bottom) - maxOf(top, other.top)
        return if (w <= 0.0 || h <= 0.0) 0.0 else w * h
    }

    companion object {
        fun ofCell(row: Int, column: Int): Rect =
            Rect(column.toDouble(), row.toDouble(), column + 1.0, row + 1.0)

        fun board(rows: Int, columns: Int): Rect =
            Rect(0.0, 0.0, columns.toDouble(), rows.toDouble())
    }
}

/** A rectangle in source-image pixels. */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    init {
        require(right > left) { "right must be greater than left" }
        require(bottom > top) { "bottom must be greater than top" }
    }

    val width: Int get() = right - left
    val height: Int get() = bottom - top
}
