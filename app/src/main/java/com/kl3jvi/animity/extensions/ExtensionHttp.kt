package com.kl3jvi.animity.extensions

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * The only HTTP client extensions and repositories reach. Built here, not taken from Hilt, so it
 * never gains the app's interceptors: no AniList token, cookies or cache ever go out with an
 * extension's request.
 */
internal object ExtensionHttp {
    /** Largest body handed to an extension or read as a repository file. */
    const val MAX_BODY_BYTES = 5L * 1024 * 1024

    val client: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()

    /** http and https only. */
    fun parse(url: String): HttpUrl? = url.toHttpUrlOrNull()

    /** Runs [request] and [read]s the response on the IO dispatcher, then closes it. */
    suspend fun <T> execute(request: Request, read: (Response) -> T): T =
        withContext(Dispatchers.IO) { client.newCall(request).execute().use(read) }

    /** GETs [url] and returns its bytes, refusing anything over [MAX_BODY_BYTES]. */
    suspend fun download(url: String): ByteArray {
        val httpUrl = parse(url) ?: throw IOException("Not an http(s) URL: $url")
        return execute(Request.Builder().url(httpUrl).build()) { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            val body = response.peekBody(MAX_BODY_BYTES + 1).bytes()
            if (body.size > MAX_BODY_BYTES) throw IOException("$url is larger than ${MAX_BODY_BYTES / 1024} KB")
            body
        }
    }
}
