package com.ahmedbadr.myai.gemini

/**
 * Returns only newly imported draft images. Images already attached to the message being
 * edited remain owned by the persisted message until the edit is successfully saved.
 */
internal fun imagesToDeleteWhenDraftIsDiscarded(
    selectedImages: List<StoredGeminiImage>,
    originalImageNames: Set<String>
): List<StoredGeminiImage> =
    selectedImages.filterNot { it.fileName in originalImageNames }
        .distinctBy { it.fileName }

/** Original attachments must remain on disk while an edit is only a draft. */
internal fun shouldDeleteImageWhenRemovedFromDraft(
    image: StoredGeminiImage,
    originalImageNames: Set<String>
): Boolean = image.fileName !in originalImageNames

/**
 * Persisted attachments are eligible for cleanup only after the message replacement succeeds.
 * Returning no candidates on failure keeps the original message's files intact.
 */
internal fun imagesToDeleteAfterEditSave(
    saveSucceeded: Boolean,
    candidates: List<StoredGeminiImage>,
    stillReferencedNames: Set<String>
): List<StoredGeminiImage> {
    if (!saveSucceeded) return emptyList()
    return candidates.filterNot { it.fileName in stillReferencedNames }
        .distinctBy { it.fileName }
}
