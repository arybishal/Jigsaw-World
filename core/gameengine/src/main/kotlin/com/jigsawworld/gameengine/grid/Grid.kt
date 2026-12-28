package com.jigsawworld.gameengine.grid

import kotlin.math.abs

/** Rows and columns of one puzzle. Total pieces always equals rows x columns. */
data class Grid(val rows: Int, val columns: Int) {
    init {
        require(rows > 0) { "rows must be positive" }
        require(columns > 0) { "columns must be positive" }
    }

    val pieceCount: Int get() = rows * columns

    fun rowOf(pieceId: Int): Int = pieceId / columns

    fun columnOf(pieceId: Int): Int = pieceId % columns

    fun pieceIdAt(row: Int, column: Int): Int {
        require(row in 0 until rows) { "row out of range" }
        require(column in 0 until columns) { "column out of range" }
        return row * columns + column
    }

    val aspectRatio: Double get() = columns.toDouble() / rows.toDouble()
}

object GridFactory {
    /**
     * Picks the factor pair closest to the board aspect ratio, per GAME_ENGINE.md
     * section 3. Ties go to the lower row count.
     */
    fun forPieceCount(pieceCount: Int, boardAspectRatio: Double): Grid {
        require(pieceCount >= 4) { "piece count must be at least 4" }
        require(boardAspectRatio > 0.0) { "aspect ratio must be positive" }

        val candidates = mutableListOf<Grid>()
        var divisor = 1
        while (divisor * divisor <= pieceCount) {
            if (pieceCount % divisor == 0) {
                val other = pieceCount / divisor
                candidates += Grid(divisor, other)
                if (divisor != other) candidates += Grid(other, divisor)
            }
            divisor++
        }

        return candidates.minWithOrNull(
            compareBy(
                { abs(it.aspectRatio - boardAspectRatio) },
                { it.rows },
                { it.rows },
            ),
        ) ?: error("no grid found for $pieceCount pieces")
    }
}

object PieceCountPresets {
    /** Custom-photo presets. Classic levels use their own fixed counts. */
    val Custom: List<Int> = listOf(9, 16, 36, 64, 100, 144, 256)

    /** Classic level progression from DESIGN.md section 7. */
    val ClassicProgression: List<Int> = listOf(12, 24, 36, 48, 72, 100, 144)
}
