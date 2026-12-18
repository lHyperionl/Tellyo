package com.tellyo.app.core.epg

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Refreshes the guide in the separate `:epg` process.
 *
 * Downloading and parsing broadcaster schedules runs long loops. On Android 9, a
 * freshly installed or updated app runs them under the JIT, whose deoptimization
 * bug can abort the whole process. Here an abort stops only the refresh: the TV
 * interface and its player keep running, and Room keeps the last saved guide.
 */
@AndroidEntryPoint
class EpgRefreshService : Service() {
    @Inject lateinit var repository: RoomEpgRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var guard: EpgRefreshCrashGuard
    private var current: Deferred<Outcome>? = null
    private val messenger = Messenger(Handler(Looper.getMainLooper()) { message ->
        if (message.what == EpgRefreshProtocol.MSG_REFRESH) {
            val replyTo = message.replyTo
            scope.launch { reply(replyTo, refreshOnce()) }
        }
        true
    })

    private class Outcome(val code: Int, val error: String? = null)

    override fun onCreate() {
        super.onCreate()
        guard = EpgRefreshCrashGuard(
            EpgRefreshCrashGuard.Preferences(getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)),
        )
        guard.recordInterruptedAttempt()
    }

    override fun onBind(intent: Intent): IBinder = messenger.binder

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** Concurrent requests share the refresh already in progress. */
    private suspend fun refreshOnce(): Outcome {
        val running = current?.takeIf { it.isActive } ?: scope.async { refresh() }.also { current = it }
        return running.await()
    }

    private suspend fun refresh(): Outcome {
        if (guard.shouldPostpone()) {
            Log.w(TAG, "Postponing guide refresh after an interrupted attempt")
            return Outcome(EpgRefreshProtocol.RESULT_POSTPONED)
        }
        guard.begin()
        var succeeded = false
        return try {
            repository.refresh()
            succeeded = true
            Outcome(EpgRefreshProtocol.RESULT_REFRESHED)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Outcome(EpgRefreshProtocol.RESULT_FAILED, error.message)
        } finally {
            guard.finish(succeeded)
        }
    }

    private fun reply(replyTo: Messenger?, outcome: Outcome) {
        val message = Message.obtain(null, EpgRefreshProtocol.MSG_RESULT, outcome.code, 0)
        message.data = Bundle().apply { putString(EpgRefreshProtocol.KEY_ERROR, outcome.error) }
        try {
            replyTo?.send(message)
        } catch (_: RemoteException) {
            // The caller left; the refreshed guide is already in Room.
        }
    }

    private companion object {
        const val TAG = "TellyoEpgRefresh"
        const val PREFERENCES = "epg_refresh_process"
    }
}

internal object EpgRefreshProtocol {
    const val MSG_REFRESH = 1
    const val MSG_RESULT = 2
    const val RESULT_REFRESHED = 0
    const val RESULT_FAILED = 1
    const val RESULT_POSTPONED = 2
    const val KEY_ERROR = "error"
}
