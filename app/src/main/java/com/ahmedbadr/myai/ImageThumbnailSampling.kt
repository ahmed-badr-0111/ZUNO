package com.ahmedbadr.myai

internal fun calculateThumbnailInSampleSize(
    width: Int,
    height: Int,
    requestedWidth: Int,
    requestedHeight: Int
): Int {
    if (width <= 0 || height <= 0) return 1
    val targetWidth = requestedWidth.coerceAtLeast(1)
    val targetHeight = requestedHeight.coerceAtLeast(1)
    var sampleSize = 1
    val halfWidth = width / 2
    val halfHeight = height / 2
    while (
        halfWidth / sampleSize >= targetWidth &&
        halfHeight / sampleSize >= targetHeight &&
        sampleSize <= Int.MAX_VALUE / 2
    ) {
        sampleSize *= 2
    }
    return sampleSize
}
