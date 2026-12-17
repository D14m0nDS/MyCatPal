package com.mycatpal.app.domain

/** Pixel dimensions of an image; both sides are positive. */
data class ImageSize(val width: Int, val height: Int) {
    init {
        require(width > 0 && height > 0) { "Image size must be positive: ${width}x$height" }
    }
}

/** Longest side of a stored packaging image (SPEC §8: about 1024 px). */
const val MAX_IMAGE_LONG_SIDE = 1024

/** The size to store: no side longer than [maxLongSide], never enlarged. */
fun targetImageSize(source: ImageSize, maxLongSide: Int = MAX_IMAGE_LONG_SIDE): ImageSize {
    require(maxLongSide > 0) { "Longest side must be positive: $maxLongSide" }
    val long = maxOf(source.width, source.height)
    if (long <= maxLongSide) return source
    // Integer math, rounded half up; a very thin image keeps at least one pixel.
    fun scaled(side: Int) = ((side.toLong() * maxLongSide + long / 2) / long).toInt().coerceAtLeast(1)
    return ImageSize(scaled(source.width), scaled(source.height))
}
