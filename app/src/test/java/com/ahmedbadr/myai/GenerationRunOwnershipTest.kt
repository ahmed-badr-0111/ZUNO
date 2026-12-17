package com.ahmedbadr.myai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationRunOwnershipTest {
    @Test
    fun newerGenerationTakesOwnershipFromPreviousRun() {
        val ownership = GenerationRunOwnership()

        val oldRun = ownership.begin()
        assertTrue(ownership.isCurrent(oldRun))

        val newRun = ownership.begin()

        assertFalse(ownership.isCurrent(oldRun))
        assertTrue(ownership.isCurrent(newRun))
    }

    @Test
    fun clearingConversationStateInvalidatesTheCurrentRun() {
        val ownership = GenerationRunOwnership()
        val run = ownership.begin()

        ownership.invalidate()

        assertFalse(ownership.isCurrent(run))
    }
}
