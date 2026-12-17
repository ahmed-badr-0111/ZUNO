package com.ahmedbadr.myai.gemini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiImageContextSelectorTest {
    private fun candidate(turn: Int, image: Int, size: Long) =
        GeminiImageCandidate(GeminiImageReference(turn, image), size)

    @Test
    fun prioritizesNewestTurnBeforeOlderImages() {
        val result = selectGeminiImageContext(listOf(
            candidate(0, 0, 5),
            candidate(1, 0, 5),
            candidate(2, 0, 5)
        ), maxImages = 2, maxTotalBytes = 10)

        assertEquals(
            setOf(GeminiImageReference(1, 0), GeminiImageReference(2, 0)),
            result.selected
        )
        assertEquals(1, result.omittedCount)
        assertEquals(10L, result.totalBytes)
    }

    @Test
    fun preservesAttachmentOrderWithinTheNewestTurn() {
        val result = selectGeminiImageContext(listOf(
            candidate(3, 0, 2),
            candidate(3, 1, 2),
            candidate(2, 0, 2)
        ), maxImages = 2, maxTotalBytes = 4)

        assertEquals(
            setOf(GeminiImageReference(3, 0), GeminiImageReference(3, 1)),
            result.selected
        )
    }

    @Test
    fun keepsNewImagesWhenHistoricalImagesWouldExceedCombinedBudget() {
        val result = selectGeminiImageContext(listOf(
            candidate(0, 0, 7L * 1024L * 1024L),
            candidate(1, 0, 5L * 1024L * 1024L),
            candidate(2, 0, 6L * 1024L * 1024L)
        ))

        assertTrue(GeminiImageReference(2, 0) in result.selected)
        assertTrue(GeminiImageReference(1, 0) in result.selected)
        assertFalse(GeminiImageReference(0, 0) in result.selected)
        assertEquals(1, result.omittedCount)
        assertEquals(11L * 1024L * 1024L, result.totalBytes)
    }

    @Test
    fun enforcesFourImagesAcrossTheWholeRequest() {
        val candidates = (0..5).map { candidate(it, 0, 1) }
        val result = selectGeminiImageContext(candidates)

        assertEquals(4, result.selected.size)
        assertEquals(2, result.omittedCount)
        assertTrue(GeminiImageReference(5, 0) in result.selected)
        assertTrue(GeminiImageReference(4, 0) in result.selected)
        assertFalse(GeminiImageReference(1, 0) in result.selected)
    }

    @Test
    fun rejectsInvalidImageSizesRatherThanSilentlyHidingCorruptFiles() {
        val empty = runCatching {
            selectGeminiImageContext(listOf(candidate(0, 0, 0)))
        }.exceptionOrNull()
        val oversized = runCatching {
            selectGeminiImageContext(listOf(candidate(0, 0, 8L * 1024L * 1024L + 1)))
        }.exceptionOrNull()

        assertTrue(empty is IllegalArgumentException)
        assertTrue(oversized is IllegalArgumentException)
    }
}
