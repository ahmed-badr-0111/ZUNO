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
