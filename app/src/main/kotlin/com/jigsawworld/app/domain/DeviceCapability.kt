package com.jigsawworld.app.domain

import com.jigsawworld.gameengine.grid.PieceCountPresets

/**
 * Custom-photo piece limits (RULES.md 5a). 256 pieces needs a large memory
 * class; smaller devices stop at 144.
 */
object DeviceCapability {
    const val HIGH_MEMORY_CLASS_MB = 256

    fun maxPieceCount(memoryClassMb: Int): Int =
        if (memoryClassMb >= HIGH_MEMORY_CLASS_MB) 256 else 144

    fun presets(memoryClassMb: Int): List<Int> =
        PieceCountPresets.Custom.filter { it <= maxPieceCount(memoryClassMb) }
}
