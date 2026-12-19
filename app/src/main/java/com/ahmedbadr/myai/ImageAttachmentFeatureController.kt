package com.ahmedbadr.myai

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmedbadr.myai.gemini.GeminiGenerateContentClient
import com.ahmedbadr.myai.gemini.GeminiImageAttachmentStore
import com.ahmedbadr.myai.gemini.StoredGeminiImage
import com.ahmedbadr.myai.gemini.imagesToDeleteAfterEditSave
import com.ahmedbadr.myai.gemini.imagesToDeleteWhenDraftIsDiscarded
import com.ahmedbadr.myai.gemini.shouldDeleteImageWhenRemovedFromDraft
import kotlinx.coroutines.CancellationException

/** Owns selected chat-image state, import validation, draft lifecycle, and attachment cleanup. */
internal class ImageAttachmentFeatureController(
    context: Context,
    private val imageStore: GeminiImageAttachmentStore
) {
    private val appContext = context.applicationContext

    var selectedImages by mutableStateOf<List<StoredGeminiImage>>(emptyList())
        private set
    private var originalImageNames: Set<String> = emptySet()

    suspend fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        require(selectedImages.size + uris.size <= GeminiGenerateContentClient.MAX_IMAGES_PER_REQUEST) {
            "Choose up to four images in one message."
        }
        val imported = mutableListOf<StoredGeminiImage>()
        try {
            uris.forEach { imported += imageStore.saveFromUri(appContext, it) }
            require((selectedImages + imported).sumOf { it.sizeBytes } <= GeminiGenerateContentClient.MAX_TOTAL_IMAGE_BYTES) {
                "The combined images must not exceed 12 MB."
            }
            selectedImages = selectedImages + imported
        } catch (cancelled: CancellationException) {
            runCatching { imageStore.delete(imported) }
            throw cancelled
        } catch (error: Exception) {
            runCatching { imageStore.delete(imported) }
            throw error
        }
    }

    fun beginEditing(images: List<StoredGeminiImage>) {
        selectedImages = images
        originalImageNames = images.map { it.fileName }.toSet()
    }

    fun takeForSend(): Pair<List<StoredGeminiImage>, String?> {
        val images = selectedImages.toList()
        val attachmentsJson = images.takeIf { it.isNotEmpty() }?.let(imageStore::encodeMetadata)
        selectedImages = emptyList()
        return images to attachmentsJson
    }

    fun restoreAfterFailedSend(images: List<StoredGeminiImage>) {
        selectedImages = images
    }

    suspend fun completeEditSave(candidates: List<StoredGeminiImage>, stillReferencedNames: Set<String>) {
        val noLongerOwned = imagesToDeleteAfterEditSave(true, candidates, stillReferencedNames)
        originalImageNames = emptySet()
        imageStore.delete(noLongerOwned)
    }

    fun removeImage(index: Int): List<StoredGeminiImage> {
        val image = selectedImages.getOrNull(index) ?: return emptyList()
        selectedImages = selectedImages.filterIndexed { itemIndex, _ -> itemIndex != index }
        return if (shouldDeleteImageWhenRemovedFromDraft(image, originalImageNames)) listOf(image) else emptyList()
    }

    fun discardDraft(): List<StoredGeminiImage> {
        val discarded = imagesToDeleteWhenDraftIsDiscarded(selectedImages, originalImageNames)
        selectedImages = emptyList()
        originalImageNames = emptySet()
        return discarded
    }
}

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
