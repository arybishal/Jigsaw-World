package com.jigsawworld.gameengine.geometry

import com.jigsawworld.gameengine.model.PuzzleConfig

enum class EdgeOrientation { VERTICAL, HORIZONTAL }

/** TAB bulges out of the left/top piece; BLANK is its matching indent. */
enum class EdgeType { TAB, BLANK }

/** Identifies one internal edge by the top-left cell of the pair it separates. */
data class EdgeKey(
    val row: Int,
    val column: Int,
    val orientation: EdgeOrientation,
)

/**
 * The seeded shape parameters of one internal edge (cell units). Every edge
 * draws its own values, so no two edges — and therefore no two pieces — in a
 * puzzle share the identical shape.
 */
data class EdgeProfile(
    /** Tab centre along the edge, 0..1 (position varies per edge). */
    val center: Double,
    /** How far the tab protrudes / blank cuts in (tab size/depth). */
    val depth: Double,
    /** Half the tab head width along the edge (head width varies). */
    val headHalfWidth: Double,
    /** Half the neck width where the tab joins the piece (neck varies). */
    val neckHalfWidth: Double,
    /** Neck length before the head starts. */
    val neckLength: Double,
)

/** One shared edge, generated once and used by both neighbours. */
data class EdgeShape(
    val key: EdgeKey,
    val type: EdgeType,
    val commands: List<PathCommand>,
    val profile: EdgeProfile? = null,
)

enum class PieceSide { TOP, RIGHT, BOTTOM, LEFT }

data class Piece(
    val index: Int,
    val row: Int,
    val column: Int,
) {
    val bounds: Rect get() = Rect.ofCell(row, column)
}

/** A piece with its four side paths and its closed outline, all in cell space. */
data class PieceGeometry(
    val piece: Piece,
    val sides: Map<PieceSide, List<PathCommand>>,
    val outline: List<PathCommand>,
)

data class PuzzleGeometry(
    val config: PuzzleConfig,
    val pieces: List<PieceGeometry>,
    val edges: Map<EdgeKey, EdgeShape>,
) {
    init {
        require(pieces.size == config.grid.pieceCount) { "piece count does not match grid" }
    }

    fun pieceAt(row: Int, column: Int): PieceGeometry {
        val id = config.grid.pieceIdAt(row, column)
        return pieces[id]
    }
}
