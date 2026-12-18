package com.tellyo.app.core.epg

import android.content.SharedPreferences

/**
 * Backs off after a guide refresh whose process died before it finished.
 *
 * Android 9's runtime can abort a freshly installed app while its JIT replaces a
 * long-running parser or download loop. Guide refreshes run in their own process,
 * so such an abort only stops that process. This guard stops it from restarting
 * the same refresh every few minutes while the viewer is watching TV.
 */
internal class EpgRefreshCrashGuard(
    private val store: Store,
    private val now: () -> Long = System::currentTimeMillis,
) {
    interface Store {
        /** Start time of the refresh in progress, or 0. Must be saved before the refresh begins. */
        var startedAt: Long
        var interruptedAttempts: Int
        var lastInterruptedAt: Long
    }

    /** Call once when the refresh process starts. */
    fun recordInterruptedAttempt() {
        val startedAt = store.startedAt
        if (startedAt == 0L) return
        store.interruptedAttempts += 1
        store.lastInterruptedAt = startedAt
        store.startedAt = 0L
    }

    fun shouldPostpone(): Boolean {
        val attempts = store.interruptedAttempts
        return attempts > 0 && now() < store.lastInterruptedAt + backoffMillis(attempts)
    }

    fun begin() {
        store.startedAt = now()
    }

    fun finish(succeeded: Boolean) {
        store.startedAt = 0L
        if (succeeded) store.interruptedAttempts = 0
    }

    class Preferences(private val preferences: SharedPreferences) : Store {
        // commit(): the marker must reach disk before a refresh that may abort the process.
        override var startedAt: Long
            get() = preferences.getLong(STARTED_AT, 0L)
            set(value) { preferences.edit().putLong(STARTED_AT, value).commit() }
        override var interruptedAttempts: Int
            get() = preferences.getInt(INTERRUPTED_ATTEMPTS, 0)
            set(value) { preferences.edit().putInt(INTERRUPTED_ATTEMPTS, value).commit() }
        override var lastInterruptedAt: Long
            get() = preferences.getLong(LAST_INTERRUPTED_AT, 0L)
            set(value) { preferences.edit().putLong(LAST_INTERRUPTED_AT, value).commit() }

        private companion object {
            const val STARTED_AT = "started_at"
            const val INTERRUPTED_ATTEMPTS = "interrupted_attempts"
            const val LAST_INTERRUPTED_AT = "last_interrupted_at"
        }
    }

    companion object {
        private const val FIRST_BACKOFF_MILLIS = 15 * 60_000L
        private const val MAX_BACKOFF_MILLIS = 6 * 60 * 60_000L

        /** 15 minutes, doubling per interrupted attempt, at most 6 hours. */
        fun backoffMillis(attempts: Int): Long =
            minOf(MAX_BACKOFF_MILLIS, FIRST_BACKOFF_MILLIS shl (attempts - 1).coerceIn(0, 5))
    }
}
