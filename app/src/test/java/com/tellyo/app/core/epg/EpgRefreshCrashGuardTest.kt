package com.tellyo.app.core.epg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgRefreshCrashGuardTest {
    private class MemoryStore : EpgRefreshCrashGuard.Store {
        override var startedAt = 0L
        override var interruptedAttempts = 0
        override var lastInterruptedAt = 0L
    }

    private val minute = 60_000L
    private var now = 1_000_000L
    private val store = MemoryStore()
    private fun guard() = EpgRefreshCrashGuard(store) { now }

    @Test
    fun finishedRefreshesNeverPostpone() {
        val guard = guard()
        guard.begin()
        guard.finish(succeeded = false)
        guard.recordInterruptedAttempt()
        assertFalse(guard.shouldPostpone())
    }

    @Test
    fun aRefreshThatTookItsProcessDownBacksOffAndDoubles() {
        guard().begin() // The process dies here.
        now += minute
        guard().apply { recordInterruptedAttempt() }.let { guard ->
            assertTrue(guard.shouldPostpone())
            now += 14 * minute
            assertFalse(guard.shouldPostpone())
            guard.begin() // Dies again.
        }
        now += minute
        val guard = guard().apply { recordInterruptedAttempt() }
        assertEquals(2, store.interruptedAttempts)
        // Thirty minutes from the start of the second interrupted attempt.
        now += 28 * minute
        assertTrue(guard.shouldPostpone())
        now += minute
        assertFalse(guard.shouldPostpone())
    }

    @Test
    fun aSuccessfulRefreshClearsTheBackoff() {
        guard().begin()
        val guard = guard().apply { recordInterruptedAttempt() }
        now += 15 * minute
        guard.begin()
        guard.finish(succeeded = true)
        assertEquals(0, store.interruptedAttempts)
        assertFalse(guard.shouldPostpone())
    }

    @Test
    fun backoffIsCappedAtSixHours() {
        assertEquals(15 * minute, EpgRefreshCrashGuard.backoffMillis(1))
        assertEquals(6 * 60 * minute, EpgRefreshCrashGuard.backoffMillis(20))
    }
}
