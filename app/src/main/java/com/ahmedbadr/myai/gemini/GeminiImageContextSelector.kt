package com.ahmedbadr.myai.gemini

/**
 * Stable identity of an image in the persisted conversation history.
 */
internal data class GeminiImageReference(
    val turnIndex: Int,
    val imageIndex: Int
)

internal data class GeminiImageCandidate(
    val reference: GeminiImageReference,
    val sizeBytes: Long
)

internal data class GeminiImageSelection(
    val selected: Set<GeminiImageReference>,
    val omittedCount: Int,
    val totalBytes: Long
)

/**
 * Keeps the newest user-provided image context first while enforcing the app's
 * per-request count and byte budgets. Turn order is newest-first; image order
 * within each turn remains the user's original attachment order.
 */
internal fun selectGeminiImageContext(
    candidates: List<GeminiImageCandidate>,
    maxImages: Int = 4,
    maxTotalBytes: Long = 12L * 1024L * 1024L,
    maxSingleImageBytes: Long = 8L * 1024L * 1024L
): GeminiImageSelection {
    require(maxImages >= 0) { "Image count limit cannot be negative." }
    require(maxTotalBytes >= 0L) { "Image byte limit cannot be negative." }
    require(maxSingleImageBytes > 0L) { "Per-image byte limit must be positive." }
    require(candidates.map { it.reference }.distinct().size == candidates.size) {
        "Image references must be unique."
    }
    candidates.forEach { candidate ->
        require(candidate.sizeBytes in 1..maxSingleImageBytes) {
            "A saved image is empty or exceeds the per-image size limit."
        }
    }

    val selected = LinkedHashSet<GeminiImageReference>()
    var totalBytes = 0L
    val newestFirst = candidates.sortedWith(
        compareByDescending<GeminiImageCandidate> { it.reference.turnIndex }
            .thenBy { it.reference.imageIndex }
    )

    newestFirst.forEach { candidate ->
        if (selected.size < maxImages &&
            candidate.sizeBytes <= maxTotalBytes - totalBytes
        ) {
            selected += candidate.reference
            totalBytes += candidate.sizeBytes
        }
    }

    return GeminiImageSelection(
        selected = selected,
        omittedCount = candidates.size - selected.size,
        totalBytes = totalBytes
    )
}
