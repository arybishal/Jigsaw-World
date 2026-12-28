package com.jigsawworld.gameengine.session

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
}

sealed interface PlacementOutcome {
    /** The piece snapped onto its own target and is locked in place. */
    data class Accepted(val progress: PuzzleProgress) : PlacementOutcome

    /**
     * The piece was dropped away from its target and stays on the board
     * exactly where it was dropped (clamped inside the board). It is not
     * locked and does not count as placed.
     */
    data class FreePlaced(val progress: PuzzleProgress) : PlacementOutcome

    data class Rejected(val reason: DropRejection) : PlacementOutcome
}

/**
 * Immutable progress of one puzzle session. There is no rotation and no undo.
 *
 * A piece is in exactly one of three places: the tray, free on the board at
 * [freePositions] (dropped anywhere, movable again, not counted), or locked
 * in [placedPieceIds] after a perfect match with its own target. Only locked
 * pieces count toward completion.
 */
data class PuzzleProgress(
    val config: PuzzleConfig,
    val trayOrder: List<Int>,
    val placedPieceIds: Set<Int> = emptySet(),
    /** Free board pieces: piece id -> dropped top-left, in cell space. Map order is draw order (last on top). */
    val freePositions: Map<Int, Vec2> = emptyMap(),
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
        require(freePositions.keys.all { it in 0 until count }) { "free positions contain an unknown piece" }
        require(freePositions.keys.none { it in placedPieceIds }) { "a locked piece cannot also be free" }
        require(
            freePositions.values.all {
                it.x.isFinite() && it.y.isFinite() &&
                    it.x in 0.0..(config.grid.columns - 1).toDouble() &&
                    it.y in 0.0..(config.grid.rows - 1).toDouble()
            },
        ) { "free position outside the board" }
        require(elapsedMillis >= 0L) { "elapsedMillis must not be negative" }
        require(hintsUsed >= 0) { "hintsUsed must not be negative" }
    }

    val isComplete: Boolean
        get() = placedPieceIds.size == config.grid.pieceCount

    /** Pieces still in the tray: not locked and not free on the board. */
    val remainingPieceIds: List<Int>
        get() = trayOrder.filter { it !in placedPieceIds && it !in freePositions }

    /** Deterministic hint: the first unlocked piece in tray order. */
    fun hintTargetPieceId(): Int? = trayOrder.firstOrNull { it !in placedPieceIds }

    /**
     * Drops a piece at [dropTopLeft] (its top-left corner, in cell space; the
     * value may be outside the board).
     *
     * Near its own target (within [toleranceCells] per axis, tuned by the
     * caller with [SnapTolerance] and clamped to the cap) the piece snaps to
     * a perfect match and locks. Anywhere else it free-places: it stays where
     * dropped, clamped inside the board, and can be dragged again. There is
     * no invalid drop.
     */
    fun tryPlace(
        pieceId: Int,
        dropTopLeft: Vec2,
        toleranceCells: Double = SNAP_TOLERANCE_FACTOR,
        freeClampMin: Vec2? = null,
        freeClampMax: Vec2? = null,
    ): PlacementOutcome {
        if (status == SessionStatus.COMPLETED) return PlacementOutcome.Rejected(DropRejection.PUZZLE_ALREADY_COMPLETE)
        if (status != SessionStatus.ACTIVE) return PlacementOutcome.Rejected(DropRejection.SESSION_NOT_ACTIVE)
        if (pieceId !in 0 until config.grid.pieceCount) return PlacementOutcome.Rejected(DropRejection.UNKNOWN_PIECE)
        if (pieceId in placedPieceIds) return PlacementOutcome.Rejected(DropRejection.PIECE_ALREADY_PLACED)

        val targetX = config.grid.columnOf(pieceId).toDouble()
        val targetY = config.grid.rowOf(pieceId).toDouble()
        val limit = minOf(toleranceCells, SnapTolerance.MAX_CELLS) + SNAP_EPSILON
        val perfectMatch = dropTopLeft.x.isFinite() && dropTopLeft.y.isFinite() &&
            abs(dropTopLeft.x - targetX) <= limit &&
            abs(dropTopLeft.y - targetY) <= limit

        if (perfectMatch) {
            val nextPlaced = placedPieceIds + pieceId
            val nextStatus =
                if (nextPlaced.size == config.grid.pieceCount) SessionStatus.COMPLETED else SessionStatus.ACTIVE
            return PlacementOutcome.Accepted(
                copy(
                    placedPieceIds = nextPlaced,
                    freePositions = freePositions - pieceId,
                    status = nextStatus,
                ),
            )
        }

        // Free placement clamps inside the board. The caller may narrow the
        // range further (freeClampMin/Max) so the piece outline including
        // tabs stays inside; the snap check above always uses the raw drop.
        val cellMaxX = (config.grid.columns - 1).toDouble()
        val cellMaxY = (config.grid.rows - 1).toDouble()
        val minX = (freeClampMin?.x ?: 0.0).coerceIn(0.0, cellMaxX)
        val minY = (freeClampMin?.y ?: 0.0).coerceIn(0.0, cellMaxY)
        val maxX = (freeClampMax?.x ?: cellMaxX).coerceIn(minX, cellMaxX)
        val maxY = (freeClampMax?.y ?: cellMaxY).coerceIn(minY, cellMaxY)
        val clamped = Vec2(
            x = (if (dropTopLeft.x.isFinite()) dropTopLeft.x else 0.0)
                .coerceIn(minX, maxX),
            y = (if (dropTopLeft.y.isFinite()) dropTopLeft.y else 0.0)
                .coerceIn(minY, maxY),
        )
        // Remove then re-add so the moved piece draws on top of the others.
        val nextFree = LinkedHashMap(freePositions)
        nextFree.remove(pieceId)
        nextFree[pieceId] = clamped
        return PlacementOutcome.FreePlaced(copy(freePositions = nextFree))
    }

    /**
     * Magnet power-up targets: up to [count] unplaced pieces, tray pieces
     * first (in tray order, as they fly up from below), then free board
     * pieces. Locked pieces are never selected.
     */
    fun magnetTargetPieceIds(count: Int = MAGNET_PIECE_COUNT): List<Int> {
        if (count <= 0 || status != SessionStatus.ACTIVE) return emptyList()
        val tray = remainingPieceIds
        val free = trayOrder.filter { it in freePositions && it !in placedPieceIds }
        return (tray + free).take(count)
    }

    /**
     * Locks one piece onto its exact target (Magnet auto-solve). Returns
     * the new progress, or this unchanged when the piece cannot be placed
     * (unknown, already locked, session not active). Completing the last
     * piece flips the status to COMPLETED exactly like a perfect drop.
     */
    fun autoPlace(pieceId: Int): PuzzleProgress {
        if (status != SessionStatus.ACTIVE) return this
        if (pieceId !in 0 until config.grid.pieceCount) return this
        if (pieceId in placedPieceIds) return this
        val nextPlaced = placedPieceIds + pieceId
        return copy(
            placedPieceIds = nextPlaced,
            freePositions = freePositions - pieceId,
            status = if (nextPlaced.size == config.grid.pieceCount) {
                SessionStatus.COMPLETED
            } else {
                SessionStatus.ACTIVE
            },
        )
    }

    /** Sends a free board piece back to the tray. No-op for tray/locked pieces. */
    fun returnToTray(pieceId: Int): PuzzleProgress =
        if (pieceId in freePositions) copy(freePositions = freePositions - pieceId) else this

    fun withStatus(newStatus: SessionStatus): PuzzleProgress = copy(status = newStatus)

    fun withElapsed(millis: Long): PuzzleProgress = copy(elapsedMillis = millis)

    fun withHintUsed(): PuzzleProgress = copy(hintsUsed = hintsUsed + 1)

    companion object {
        /** Base snap tolerance in cell units, from GAME_ENGINE.md section 8. */
        const val SNAP_TOLERANCE_FACTOR = SnapTolerance.BASE_CELLS

        /** Pieces one Magnet use auto-solves. */
        const val MAGNET_PIECE_COUNT = 3

        /** Absorbs floating-point noise at the exact tolerance boundary. */
        const val SNAP_EPSILON = 1e-9

        fun start(config: PuzzleConfig): PuzzleProgress = PuzzleProgress(
            config = config,
            trayOrder = DeterministicShuffle.shuffledPieceOrder(config.grid.pieceCount, config.seed),
        )
    }
}
