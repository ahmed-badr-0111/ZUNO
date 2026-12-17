package com.ahmedbadr.myai.gemini

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Serializes audio startup, mute transitions, and final resource cleanup.
 * Stop is marked synchronously so queued active operations become no-ops.
 */
internal class LiveVoiceAudioLifecycle {
    private val stopped = AtomicBoolean(false)
    private val mutex = Mutex()

    fun isStopped(): Boolean = stopped.get()

    fun markStopped(): Boolean = stopped.compareAndSet(false, true)

    suspend fun <T> withActiveLock(block: suspend () -> T): T? =
        mutex.withLock {
            if (stopped.get()) null else block()
        }

    suspend fun <T> withCleanupLock(block: suspend () -> T): T =
        mutex.withLock { block() }
}
