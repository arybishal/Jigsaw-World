package com.jigsawworld.gameengine.model

import com.jigsawworld.gameengine.grid.Grid

enum class PuzzleSourceType { CLASSIC, CUSTOM, DAILY }

/**
 * Everything needed to regenerate the same puzzle: grid, source image and seed.
 * A session stores this and never re-derives it.
 */
data class PuzzleConfig(
    val puzzleId: String,
    val sourceType: PuzzleSourceType,
    val imageRef: String,
    val grid: Grid,
    val seed: Long,
) {
    init {
        require(puzzleId.isNotBlank()) { "puzzleId must not be blank" }
        require(!puzzleId.contains('\n')) { "puzzleId must be a single line" }
        require(imageRef.isNotBlank()) { "imageRef must not be blank" }
        require(!imageRef.contains('\n')) { "imageRef must be a single line" }
    }
}
