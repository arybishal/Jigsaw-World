package com.jigsawworld.app.data.photo

import kotlin.math.min
import kotlin.math.roundToInt

data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

data class SizePair(val width: Int, val height: Int)

/**
 * Pure crop and scale math for imported photos (ARCHITECTURE.md section 7).
 * The board is 4:3, so a photo is center-cropped to 4:3 and then scaled down.
 * No Android dependency, so the rules are unit tested on the JVM.
 */
object PhotoCropper {

    const val BOARD_ASPECT = 4.0 / 3.0
    const val MIN_SHORT_SIDE = 320
    const val MAX_WIDTH = 1440
    const val MAX_HEIGHT = 1080
    const val THUMBNAIL_WIDTH = 320
    const val THUMBNAIL_HEIGHT = 240

    fun isBigEnough(width: Int, height: Int): Boolean =
        width > 0 && height > 0 && min(width, height) >= MIN_SHORT_SIDE

    /** Largest 4:3 rectangle in the center of the source image. */
    fun centerCropRect(width: Int, height: Int, aspect: Double = BOARD_ASPECT): CropRect {
        require(width > 0 && height > 0) { "image dimensions must be positive" }
        require(aspect > 0.0) { "aspect must be positive" }
        val sourceAspect = width.toDouble() / height.toDouble()
        return if (sourceAspect > aspect) {
            val cropWidth = (height * aspect).roundToInt().coerceIn(1, width)
            CropRect(left = (width - cropWidth) / 2, top = 0, width = cropWidth, height = height)
        } else {
            val cropHeight = (width / aspect).roundToInt().coerceIn(1, height)
            CropRect(left = 0, top = (height - cropHeight) / 2, width = width, height = cropHeight)
        }
    }

    /** Scales a rectangle down to fit the maximum size, keeping the aspect ratio. */
    fun fitWithin(width: Int, height: Int, maxWidth: Int = MAX_WIDTH, maxHeight: Int = MAX_HEIGHT): SizePair {
        require(width > 0 && height > 0) { "image dimensions must be positive" }
        if (width <= maxWidth && height <= maxHeight) return SizePair(width, height)
        val scale = min(maxWidth.toDouble() / width, maxHeight.toDouble() / height)
        return SizePair(
            width = (width * scale).roundToInt().coerceAtLeast(1),
            height = (height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /** Power-of-two sample factor that keeps the decoded bitmap at or under a working size. */
    fun sampleSize(width: Int, height: Int, maxSide: Int = 2048): Int {
        require(width > 0 && height > 0) { "image dimensions must be positive" }
        var sample = 1
        while (max(width, height) / sample > maxSide) sample *= 2
        return sample
    }

    private fun max(a: Int, b: Int): Int = if (a > b) a else b
}
