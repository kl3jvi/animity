package com.kl3jvi.animity.data.network.interceptor

import android.os.SystemClock
import android.util.Log
import java.io.InterruptedIOException
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Keeps AniList requests under its rate limit: 90 a minute normally, lower when AniList says so in
 * `X-RateLimit-Limit` (it drops to 30 when degraded). Requests over the budget wait for a slot; a
 * 429 pauses everything for `Retry-After` seconds and is retried once.
 */
@Singleton
class AniListRateLimitInterceptor @Inject constructor() : Interceptor {
    private val sentAt = ArrayDeque<Long>() // send times within the last minute, oldest first

    @Volatile private var limit = DEFAULT_LIMIT

    @Volatile private var pausedUntil = 0L

    override fun intercept(chain: Interceptor.Chain): Response {
        awaitSlot()
        val response = chain.proceed(chain.request())
        response.header("X-RateLimit-Limit")?.toIntOrNull()?.let { limit = it }
        if (response.code != TOO_MANY_REQUESTS) return response

        val retryAfterSeconds = response.header("Retry-After")?.toLongOrNull() ?: WINDOW_MS / 1000
        Log.w("AniListRateLimit", "Rate limited by AniList; retrying in ${retryAfterSeconds}s")
        pausedUntil = SystemClock.elapsedRealtime() + retryAfterSeconds * 1000
        response.close()
        awaitSlot()
        return chain.proceed(chain.request())
    }

    private fun awaitSlot() {
        while (true) {
            val waitMs =
                synchronized(sentAt) {
                    val now = SystemClock.elapsedRealtime()
                    while (sentAt.isNotEmpty() && now - sentAt.first() >= WINDOW_MS) sentAt.removeFirst()
                    when {
                        pausedUntil > now -> pausedUntil - now
                        sentAt.size < limit - HEADROOM -> {
                            sentAt.addLast(now)
                            0L
                        }
                        else -> sentAt.first() + WINDOW_MS - now
                    }
                }
            if (waitMs <= 0) return
            try {
                Thread.sleep(waitMs)
            } catch (e: InterruptedException) {
                throw InterruptedIOException("Cancelled while waiting for the AniList rate limit")
            }
        }
    }

    private companion object {
        const val DEFAULT_LIMIT = 90
        const val HEADROOM = 2 // AniList counts some requests we can't see, like the browser login
        const val WINDOW_MS = 60_000L
        const val TOO_MANY_REQUESTS = 429
    }
}
