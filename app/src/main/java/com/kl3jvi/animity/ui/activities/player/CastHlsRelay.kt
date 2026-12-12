package com.kl3jvi.animity.ui.activities.player

import com.kl3jvi.animity.domain.model.PlaybackSubtitle
import com.kl3jvi.animity.domain.model.SubtitleFormat
import fi.iki.elonen.NanoHTTPD
import java.io.FilterInputStream
import java.io.IOException
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody

/**
 * The Cast receiver reads HLS over HTTP. Keep the upstream URLs and provider headers on
 * the phone and serve only resources listed by the selected stream's playlists.
 */
internal class CastHlsRelay(
    private val address: InetAddress,
    source: HttpUrl,
    private val headers: Map<String, String>,
    private val http: OkHttpClient,
    private val execute: (Call) -> okhttp3.Response = Call::execute,
    private val audioLanguage: String? = null,
) : NanoHTTPD(address.hostAddress, 0) {
    private val token = UUID.randomUUID().toString()
    private val resources = ConcurrentHashMap<String, Resource>()
    private val requests = Collections.newSetFromMap(ConcurrentHashMap<Call, Boolean>())
    private val slots = Semaphore(8)
    private val playlistPath = register(source, "m3u8")
    val url: String get() = relayUrl(playlistPath)

    fun subtitleUrl(subtitle: PlaybackSubtitle): String? =
        subtitle.url.toHttpUrlOrNull()?.let { relayUrl(register(it, "vtt", subtitle.format)) }

    private fun relayUrl(path: String): String = HttpUrl.Builder()
        .scheme("http")
        .host(checkNotNull(address.hostAddress).substringBefore('%'))
        .port(listeningPort)
        .encodedPath(path)
        .build().toString()

    @Volatile
    private var stopped = false

    override fun serve(session: IHTTPSession): Response {
        val resource = resources[session.uri] ?: return empty(Response.Status.NOT_FOUND)
        val response = when (session.method) {
            Method.OPTIONS -> empty(Response.Status.NO_CONTENT)
            Method.GET, Method.HEAD -> fetch(session, resource)
            else -> empty(Response.Status.METHOD_NOT_ALLOWED)
        }
        return response.apply {
            addHeader("Access-Control-Allow-Origin", "*")
            addHeader("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS")
            addHeader("Access-Control-Allow-Headers", "Range")
            addHeader("Access-Control-Expose-Headers", "Accept-Ranges, Content-Range")
            addHeader("Access-Control-Allow-Private-Network", "true")
            addHeader("Cache-Control", "no-store")
        }
    }

    private fun fetch(session: IHTTPSession, resource: Resource): Response {
        if (stopped || !slots.tryAcquire()) return empty(Response.Status.SERVICE_UNAVAILABLE)
        val (url, subtitle) = resource
        val request = Request.Builder().url(url).apply {
            for ((name, value) in headers) header(name, value)
            header("Accept-Encoding", "identity")
            if (subtitle == null) {
                session.headers["range"]?.let { header("Range", it) }
                if (session.method == Method.HEAD) head()
            }
        }.build()
        val call = http.newCall(request)
        requests.add(call)
        var streaming = false
        try {
            if (stopped) return empty(Response.Status.SERVICE_UNAVAILABLE)
            val upstream = execute(call)
            val body = upstream.body
            val contentType = upstream.header("Content-Type") ?: "application/octet-stream"
            if (upstream.isSuccessful && subtitle != null) {
                return upstream.use {
                    val cues = toWebVtt(readText(body, MAX_SUBTITLE_BYTES), subtitle)
                    newFixedLengthResponse(Response.Status.OK, "text/vtt; charset=utf-8", cues)
                }
            }
            if (upstream.isSuccessful && session.method == Method.GET && isPlaylist(url, contentType)) {
                return upstream.use {
                    val playlist = readText(body, MAX_PLAYLIST_BYTES)
                    val rewritten = rewriteHlsPlaylist(playlist, upstream.request.url, audioLanguage) { uri, extension ->
                        register(uri, extension)
                    }
                    newFixedLengthResponse(Response.Status.OK, "application/vnd.apple.mpegurl", rewritten)
                }
            }

            val status = Response.Status.lookup(upstream.code) ?: BAD_GATEWAY
            val length = upstream.header("Content-Length")?.toLongOrNull() ?: body.contentLength()
            val input = object : FilterInputStream(body.byteStream()) {
                private var closed = false

                override fun close() {
                    if (closed) return
                    closed = true
                    try {
                        upstream.close()
                    } finally {
                        finish(call)
                    }
                }
            }
            val response = if (length >= 0) {
                newFixedLengthResponse(status, contentType, input, length)
            } else {
                newChunkedResponse(status, contentType, input)
            }
            for (name in listOf("Accept-Ranges", "Content-Range", "Content-Encoding")) {
                upstream.header(name)?.let { response.addHeader(name, it) }
            }
            streaming = true
            return response
        } catch (_: IOException) {
            return empty(BAD_GATEWAY)
        } finally {
            if (!streaming) finish(call)
        }
    }

    private fun finish(call: Call) {
        requests.remove(call)
        slots.release()
    }

    private fun register(url: HttpUrl, extension: String, subtitle: SubtitleFormat? = null): String {
        val id = UUID.nameUUIDFromBytes(url.toString().toByteArray())
        val suffix = extension.takeIf { it.matches(RESOURCE_EXTENSION) }.orEmpty()
        val path = "/$token/$id.$suffix"
        resources[path] = Resource(url, subtitle)
        return path
    }

    override fun stop() {
        stopped = true
        requests.forEach(Call::cancel)
        super.stop()
        resources.clear()
    }

    override fun useGzipWhenAccepted(response: Response): Boolean = false

    private fun empty(status: Response.IStatus) = newFixedLengthResponse(status, MIME_PLAINTEXT, "")

    private data class Resource(val url: HttpUrl, val subtitle: SubtitleFormat?)

    companion object {
        private val BAD_GATEWAY = object : Response.IStatus {
            override fun getDescription(): String = "502 Bad Gateway"
            override fun getRequestStatus(): Int = 502
        }
        private val RESOURCE_EXTENSION = Regex("[a-zA-Z0-9]{1,8}")
        private const val MAX_PLAYLIST_BYTES = 2L * 1024 * 1024

        fun startForReceiver(
            receiver: InetAddress,
            source: HttpUrl,
            headers: Map<String, String>,
            http: OkHttpClient,
            audioLanguage: String? = null,
        ): CastHlsRelay {
            val localAddress = DatagramSocket().use { socket ->
                // Ask the OS which local interface reaches this device without sending traffic.
                socket.connect(receiver, 8009)
                socket.localAddress
            }
            if (localAddress.isAnyLocalAddress || localAddress.isLoopbackAddress) {
                throw IOException("No local network route to the Cast device")
            }
            return CastHlsRelay(localAddress, source, headers, http, audioLanguage = audioLanguage).apply {
                start(SOCKET_READ_TIMEOUT, true)
            }
        }

        private fun isPlaylist(url: HttpUrl, contentType: String): Boolean =
            url.encodedPath.endsWith(".m3u8", ignoreCase = true) ||
                contentType.contains("mpegurl", ignoreCase = true)

        private fun readText(body: ResponseBody, maxBytes: Long): String {
            val source = body.source()
            if (source.request(maxBytes + 1)) throw IOException("Cast playlist or subtitle is too large")
            return source.readUtf8()
        }
    }
}

private val URI_ATTRIBUTE = Regex("""\bURI="([^"]+)"""")
private val AUDIO_GROUP = Regex("""\bGROUP-ID="([^"]+)"""")
private val AUDIO_LANGUAGE = Regex("""(?:^|,)LANGUAGE="([^"]+)"""")
private val AUDIO_FLAGS = Regex(",(?:DEFAULT|AUTOSELECT)=(?:YES|NO)")

internal fun rewriteHlsPlaylist(
    playlist: String,
    baseUrl: HttpUrl,
    audioLanguage: String? = null,
    register: (HttpUrl, String) -> String,
): String {
    fun rewrite(uri: String): String {
        val url = baseUrl.resolve(uri) ?: return uri
        return register(url, url.encodedPath.substringAfterLast('/').substringAfterLast('.', "media"))
    }

    val audioGroups = playlist.lineSequence().map(String::trim)
        .filter { it.startsWith("#EXT-X-MEDIA:TYPE=AUDIO,") }
        .groupBy { AUDIO_GROUP.find(it)?.groupValues?.get(1) }
    val selectedAudio = if (audioLanguage == null) emptyMap() else audioGroups.mapNotNull { (group, renditions) ->
        val languages = renditions.associateWith { AUDIO_LANGUAGE.find(it)?.groupValues?.get(1) }
        val chosen = languages.entries.firstOrNull { (_, language) -> audioLanguage.equals(language, ignoreCase = true) }
            ?: languages.entries.firstOrNull { (_, language) ->
                language != null && audioLanguage.substringBefore('-').equals(language.substringBefore('-'), ignoreCase = true)
            }
        chosen?.let { group to it.key }
    }.toMap()
    return playlist.lineSequence().mapNotNull { original ->
        var line = original
        if (line.trim().startsWith("#EXT-X-MEDIA:TYPE=AUDIO,")) {
            val chosen = selectedAudio[AUDIO_GROUP.find(line)?.groupValues?.get(1)]
            if (chosen != null && chosen != line.trim()) return@mapNotNull null
            if (chosen != null) line = AUDIO_FLAGS.replace(line, "") + ",DEFAULT=YES,AUTOSELECT=YES"
        }
        val value = line.trim()
        when {
            value.isEmpty() -> line
            value.startsWith("#") -> URI_ATTRIBUTE.replace(line) { match ->
                "URI=\"${rewrite(match.groupValues[1])}\""
            }
            else -> rewrite(value)
        }
    }.joinToString("\n")
}
