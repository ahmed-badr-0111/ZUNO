package com.ahmedbadr.myai

/**
 * Identifies the generation that currently owns shared streaming UI state.
 *
 * A cancelled coroutine may still execute its catch/finally blocks after a newer
 * generation has started. Only the current run is allowed to publish or clear state.
 */
internal class GenerationRunOwnership {
    private var currentRunId = 0L

    fun begin(): Long {
        currentRunId += 1
        return currentRunId
    }

    fun invalidate(): Long {
        currentRunId += 1
        return currentRunId
    }

    fun isCurrent(runId: Long): Boolean = runId == currentRunId
}
