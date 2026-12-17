package com.ahmedbadr.myai.gemini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageAttachmentLifecycleTest {
    private fun image(name: String) = StoredGeminiImage(
        fileName = name,
        mimeType = "image/jpeg",
        displayName = name,
        sizeBytes = 128L
    )

    @Test
    fun removingAnOriginalAttachmentFromEditDraftDoesNotDeleteItsFile() {
        val original = image("original.img")

        assertFalse(shouldDeleteImageWhenRemovedFromDraft(original, setOf(original.fileName)))
    }

    @Test
    fun removingANewAttachmentFromEditDraftDeletesItsFile() {
        val added = image("added.img")

        assertTrue(shouldDeleteImageWhenRemovedFromDraft(added, setOf("original.img")))
    }

    @Test
    fun discardingEditDeletesOnlyNewImagesAndKeepsOriginalAttachments() {
        val original = image("original.img")
        val added = image("added.img")

        assertEquals(
            listOf(added),
            imagesToDeleteWhenDraftIsDiscarded(listOf(original, added), setOf(original.fileName))
        )
    }

    @Test
    fun discardingNormalDraftDeletesAllSelectedImages() {
        val first = image("first.img")
        val second = image("second.img")

        assertEquals(
            listOf(first, second),
            imagesToDeleteWhenDraftIsDiscarded(listOf(first, second), emptySet())
        )
    }

    @Test
    fun failedEditSaveNeverSchedulesOriginalAttachmentsForDeletion() {
        val original = image("original.img")

        assertTrue(
            imagesToDeleteAfterEditSave(
                saveSucceeded = false,
                candidates = listOf(original),
                stillReferencedNames = emptySet()
            ).isEmpty()
        )
    }

    @Test
    fun successfulEditSaveDeletesOnlyAttachmentsNoLongerReferenced() {
        val old = image("old.img")
        val stillUsed = image("still-used.img")

        assertEquals(
            listOf(old),
            imagesToDeleteAfterEditSave(
                saveSucceeded = true,
                candidates = listOf(old, stillUsed),
                stillReferencedNames = setOf(stillUsed.fileName)
            )
        )
    }

    @Test
    fun discardCleanupDoesNotReturnDuplicateFiles() {
        val added = image("added.img")

        assertEquals(
            listOf(added),
            imagesToDeleteWhenDraftIsDiscarded(listOf(added, added), emptySet())
        )
    }
}
