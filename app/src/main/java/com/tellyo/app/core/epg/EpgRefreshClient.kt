package com.tellyo.app.core.epg

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Asks [EpgRefreshService] to refresh the guide and waits for its result. */
@Singleton
class EpgRefreshClient @Inject constructor(@ApplicationContext private val context: Context) {
    /**
     * Returns after a refresh or a postponed one. Throws [IOException] when the
     * refresh failed or its process stopped; the caller's process is unaffected.
     */
    suspend fun refresh(): Unit = withContext(Dispatchers.Main.immediate) {
        withTimeout(REFRESH_TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                val finished = AtomicBoolean(false)
                lateinit var connection: ServiceConnection
                fun finish(error: Throwable?) {
                    if (!finished.compareAndSet(false, true)) return
                    runCatching { context.unbindService(connection) }
                    if (error == null) continuation.resume(Unit) else continuation.resumeWithException(error)
                }
                val replies = Messenger(Handler(Looper.getMainLooper()) { message ->
                    if (message.what == EpgRefreshProtocol.MSG_RESULT) {
                        finish(when (message.arg1) {
                            EpgRefreshProtocol.RESULT_FAILED ->
                                IOException(message.data.getString(EpgRefreshProtocol.KEY_ERROR))
                            else -> null
                        })
                    }
                    true
                })
                connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName, service: IBinder) {
                        val request = Message.obtain(null, EpgRefreshProtocol.MSG_REFRESH).apply { replyTo = replies }
                        try {
                            Messenger(service).send(request)
                        } catch (error: RemoteException) {
                            finish(IOException(null, error))
                        }
                    }

                    // The refresh process stopped, for example after a runtime abort.
                    override fun onServiceDisconnected(name: ComponentName) = finish(IOException())
                    override fun onBindingDied(name: ComponentName) = finish(IOException())
                    override fun onNullBinding(name: ComponentName) = finish(IOException())
                }
                continuation.invokeOnCancellation {
                    if (finished.compareAndSet(false, true)) runCatching { context.unbindService(connection) }
                }
                val bound = runCatching {
                    context.bindService(
                        Intent(context, EpgRefreshService::class.java),
                        connection,
                        Context.BIND_AUTO_CREATE,
                    )
                }.getOrDefault(false)
                if (!bound) finish(IOException())
            }
        }
    }

    private companion object {
        // A slow TV box can take minutes to download and parse every schedule.
        const val REFRESH_TIMEOUT_MILLIS = 10 * 60_000L
    }
}

/**
 * Reads the guide from Room in this process and refreshes it in `:epg`.
 * [RoomEpgRepository] builds its network providers lazily, so they are only
 * created in the refresh process.
 */
@Singleton
class ProcessIsolatedEpgRepository @Inject constructor(
    private val local: RoomEpgRepository,
    private val client: EpgRefreshClient,
) : EpgRepository {
    override fun observePrograms(channelId: String, from: java.time.Instant, to: java.time.Instant) =
        local.observePrograms(channelId, from, to)

    override fun observePrograms(channelIds: List<String>, from: java.time.Instant, to: java.time.Instant) =
        local.observePrograms(channelIds, from, to)

    override suspend fun refresh() = client.refresh()
}
