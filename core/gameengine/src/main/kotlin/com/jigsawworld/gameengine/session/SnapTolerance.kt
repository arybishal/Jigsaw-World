package com.jigsawworld.gameengine.session

/**
 * Snap tolerance policy, tuned in Phase 6 (see PHASE_6_REPORT.md).
 *
 * A fixed 0.30-cell box is comfortable on a 3x4 or 4x4 board, but it becomes
 * very tight when a cell is small (144/256 pieces on a phone): 0.30 of a 22dp
 * cell is only 6.6dp of finger error. The policy keeps a minimum finger
 * distance and never goes above 0.45 cell, so a drop is still nearer to its own
 * target than to the middle of a neighbour cell.
 */
object SnapTolerance {
    /** Base box from GAME_ENGINE.md section 8. */
    const val BASE_CELLS = 0.30

    /** Upper bound; keeps the box below half a cell. */
    const val MAX_CELLS = 0.45

    /**
     * @param cellSizePx size of one board cell in pixels.
     * @param minPointerPx smallest accepted finger offset in pixels.
     */
    fun cellsFor(cellSizePx: Float, minPointerPx: Float): Double {
        if (cellSizePx <= 0f || minPointerPx <= 0f) return BASE_CELLS
        val byPixels = (minPointerPx / cellSizePx).toDouble()
        return maxOf(BASE_CELLS, minOf(byPixels, MAX_CELLS))
    }
}
