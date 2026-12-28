package com.jigsawworld.gameengine.random

/**
 * SplitMix64. A fixed, documented generator keeps shuffle and edge shapes
 * identical across app versions and JVM/Android targets.
 */
class SplitMix64(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    fun nextDouble(): Double = (nextLong() ushr 11) * DOUBLE_UNIT

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        return (nextLong().ushr(1) % bound).toInt()
    }

    companion object {
        private const val GOLDEN_GAMMA = -0x61c8864680b583ebL
        private const val MIX_1 = -0x40a7b892e31b1a47L
        private const val MIX_2 = -0x6b2fb644ecceee15L
        private const val DOUBLE_UNIT = 1.0 / (1L shl 53)
    }
}
