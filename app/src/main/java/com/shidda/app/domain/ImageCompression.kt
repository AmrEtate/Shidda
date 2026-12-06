package com.shidda.app.domain

/**
 * Phase 3 (point 1) — photo compression policy, pure and unit-testable.
 * Every exercise photo copied into exercise_photos is scaled so its
 * longest side is at most [MAX_DIMENSION] px and saved as JPEG at
 * [JPEG_QUALITY]%. This keeps the app light and the Phase 8 backup ZIP
 * small, even when the gallery / camera source is a 12MP photo.
 */
object ImageCompression {
    const val MAX_DIMENSION = 1080
    const val JPEG_QUALITY = 80

    /** Scaled (width, height) keeping the aspect ratio. No upscaling. */
    fun scaledSize(width: Int, height: Int, maxDimension: Int = MAX_DIMENSION): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return width to height
        val longest = maxOf(width, height)
        if (longest <= maxDimension) return width to height
        val scale = maxDimension.toDouble() / longest
        return (width * scale).toInt() to (height * scale).toInt()
    }

    fun needsCompression(width: Int, height: Int, maxDimension: Int = MAX_DIMENSION): Boolean =
        maxOf(width, height) > maxDimension
}
