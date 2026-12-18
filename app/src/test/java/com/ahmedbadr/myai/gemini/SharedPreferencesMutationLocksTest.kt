package com.ahmedbadr.myai.gemini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class SharedPreferencesMutationLocksTest {
    @Test
    fun eachServiceUsesOneStableProcessWideLock() {
        assertSame(SharedPreferencesMutationLocks.smartApiPool, SharedPreferencesMutationLocks.smartApiPool)
        assertSame(SharedPreferencesMutationLocks.modelUsageTracker, SharedPreferencesMutationLocks.modelUsageTracker)
    }

    @Test
    fun sharedServiceLockPreventsLostReadModifyWriteUpdates() {
        val lock = SharedPreferencesMutationLocks.modelUsageTracker
        val value = AtomicInteger(0)
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val workers = List(2) {
            thread {
                ready.countDown()
                start.await()
                repeat(5_000) {
                    synchronized(lock) {
                        value.set(value.get() + 1)
                    }
                }
            }
        }
        ready.await()
        start.countDown()
        workers.forEach { it.join() }
        assertEquals(10_000, value.get())
    }
}
