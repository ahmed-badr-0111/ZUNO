package com.ahmedbadr.myai.gemini

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes audio startup, mute transitions, and final resource cleanup.
 * Stop is marked synchronously so queued active operations become no-ops.
 */
internal class LiveVoiceAudioLifecycle {
    private val stateLock = Any()
    private var stopped = false
    private val mutex = Mutex()

    fun isStopped(): Boolean = synchronized(stateLock) { stopped }

    fun markStopped(): Boolean = synchronized(stateLock) {
        if (stopped) false else {
            stopped = true
            true
        }
    }

    fun runIfActive(block: () -> Unit): Boolean = synchronized(stateLock) {
        if (stopped) false else {
            block()
            true
        }
    }

    fun <T : Any> valueIfActive(block: () -> T): T? = synchronized(stateLock) {
        if (stopped) null else block()
    }

    suspend fun <T> withActiveLock(block: suspend () -> T): T? =
        mutex.withLock {
            if (isStopped()) null else block()
        }

    suspend fun <T> withCleanupLock(block: suspend () -> T): T =
        mutex.withLock { block() }
}
