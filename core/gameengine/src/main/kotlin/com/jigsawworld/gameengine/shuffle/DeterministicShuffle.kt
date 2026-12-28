package com.jigsawworld.gameengine.shuffle

import com.jigsawworld.gameengine.random.SplitMix64

/**
 * Tray order and starting order come from the session seed. The same seed
 * always gives the same order, on every device and app version.
 */
object DeterministicShuffle {

    private const val SHUFFLE_SALT = 0x5DEECE66DL

    fun shuffledPieceOrder(pieceCount: Int, seed: Long): List<Int> {
        require(pieceCount > 0) { "piece count must be positive" }
        val rng = SplitMix64(seed xor SHUFFLE_SALT)
        val order = MutableList(pieceCount) { it }
        for (index in pieceCount - 1 downTo 1) {
            val swapWith = rng.nextInt(index + 1)
            val value = order[index]
            order[index] = order[swapWith]
            order[swapWith] = value
        }
        return order
    }
}
