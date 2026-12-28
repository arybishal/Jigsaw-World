package com.jigsawworld.gameengine.session

import com.jigsawworld.gameengine.geometry.Rect
import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.shuffle.DeterministicShuffle
import kotlin.math.abs

enum class SessionStatus { ACTIVE, PAUSED, COMPLETED, ABANDONED }

enum class DropRejection {
    SESSION_NOT_ACTIVE,
    PUZZLE_ALREADY_COMPLETE,
    UNKNOWN_PIECE,
    PIECE_ALREADY_PLACED,
    OUTSIDE_BOARD,
    TOO_FAR_FROM_TARGET,
}

sealed interface PlacementOutcome {
    data class Accepted(val progress: PuzzleProgress) : PlacementOutcome
    data class Rejected(val reason: DropRejection) : PlacementOutcome
}

/**
 * Immutable progress of one puzzle session. There is no rotation, no undo and
 * no nearest-cell placement: a drop is accepted only on the piece's own target.
 */
data class PuzzleProgress(
    val config: PuzzleConfig,
    val trayOrder: List<Int>,
    val placedPieceIds: Set<Int> = emptySet(),
    val elapsedMillis: Long = 0L,
    val hintsUsed: Int = 0,
    val status: SessionStatus = SessionStatus.ACTIVE,
) {
    init {
        val count = config.grid.pieceCount
        require(trayOrder.size == count) { "tray order does not match piece count" }
        require(trayOrder.toSet().size == count) { "tray order contains duplicates" }
        require(trayOrder.all { it in 0 until count }) { "tray order contains an unknown piece" }
        require(placedPieceIds.all { it in 0 until count }) { "placed set contains an unknown piece" }
        require(elapsedMillis >= 0L) { "elapsedMillis must not be negative" }
        require(hintsUsed >= 0) { "hintsUsed must not be negative" }
    }

    val isComplete: Boolean
        get() = placedPieceIds.size == config.grid.pieceCount

    val remainingPieceIds: List<Int>
        get() = trayOrder.filter { it !in placedPieceIds }

    /** Deterministic hint: the first unplaced piece in tray order. */
    fun hintTargetPieceId(): Int? = remainingPieceIds.firstOrNull()

    /**
     * @param dropTopLeft where the player released the piece's top-left corner,
     * in cell space. The value may be outside the board.
     * @param toleranceCells accepted offset per axis. The caller tunes this from
     * the board pixel size with [SnapTolerance]; values above the cap are clamped.
     */
    fun tryPlace(
        pieceId: Int,
        dropTopLeft: Vec2,
        toleranceCells: Double = SNAP_TOLERANCE_FACTOR,
    ): PlacementOutcome {
        if (status == SessionStatus.COMPLETED) return PlacementOutcome.Rejected(DropRejection.PUZZLE_ALREADY_COMPLETE)
        if (status != SessionStatus.ACTIVE) return PlacementOutcome.Rejected(DropRejection.SESSION_NOT_ACTIVE)
        if (pieceId !in 0 until config.grid.pieceCount) return PlacementOutcome.Rejected(DropRejection.UNKNOWN_PIECE)
        if (pieceId in placedPieceIds) return PlacementOutcome.Rejected(DropRejection.PIECE_ALREADY_PLACED)

        val row = config.grid.rowOf(pieceId)
        val column = config.grid.columnOf(pieceId)
        val target = Rect.ofCell(row, column)
        val board = Rect.board(config.grid.rows, config.grid.columns)

        if (target.overlapArea(board) < 0.5 * target.width * target.height) {
            return PlacementOutcome.Rejected(DropRejection.OUTSIDE_BOARD)
        }

        val dx = abs(dropTopLeft.x - target.left)
        val dy = abs(dropTopLeft.y - target.top)
        val limit = minOf(toleranceCells, SnapTolerance.MAX_CELLS) + SNAP_EPSILON
        if (dx > limit || dy > limit) {
            return PlacementOutcome.Rejected(DropRejection.TOO_FAR_FROM_TARGET)
        }

        val nextPlaced = placedPieceIds + pieceId
        val nextStatus = if (nextPlaced.size == config.grid.pieceCount) SessionStatus.COMPLETED else SessionStatus.ACTIVE
        return PlacementOutcome.Accepted(
            copy(placedPieceIds = nextPlaced, status = nextStatus),
        )
    }

    fun withStatus(newStatus: SessionStatus): PuzzleProgress = copy(status = newStatus)

    fun withElapsed(millis: Long): PuzzleProgress = copy(elapsedMillis = millis)

    fun withHintUsed(): PuzzleProgress = copy(hintsUsed = hintsUsed + 1)

    companion object {
        /** Base snap tolerance in cell units, from GAME_ENGINE.md section 8. */
        const val SNAP_TOLERANCE_FACTOR = SnapTolerance.BASE_CELLS

        /** Absorbs floating-point noise at the exact tolerance boundary. */
        const val SNAP_EPSILON = 1e-9

        fun start(config: PuzzleConfig): PuzzleProgress = PuzzleProgress(
            config = config,
            trayOrder = DeterministicShuffle.shuffledPieceOrder(config.grid.pieceCount, config.seed),
        )
    }
}
