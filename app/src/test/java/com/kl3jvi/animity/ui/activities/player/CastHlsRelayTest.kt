package com.kl3jvi.animity.ui.activities.player

import com.kl3jvi.animity.domain.model.PlaybackSubtitle
import com.kl3jvi.animity.domain.model.SubtitleFormat
import java.net.InetAddress
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CastHlsRelayTest {
    @Test
    fun relaysNestedPlaylistsKeysAndByteRangesWithProviderHeaders() {
        val provider = "https://provider.example/"
        val master = "https://cdn.example/title/master.m3u8".toHttpUrl()
        val upstream = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals(provider, request.header("Referer"))
            val response = Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            when (request.url.encodedPath) {
                "/title/master.m3u8" -> response.code(200).message("OK")
                    .body(
                        """
                        #EXTM3U
                        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",LANGUAGE="ja",URI="ja.m3u8",DEFAULT=YES
                        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",LANGUAGE="en",URI="en.m3u8",DEFAULT=NO
                        #EXT-X-STREAM-INF:BANDWIDTH=2000000,AUDIO="aud"
                        variant/index.m3u8?signature=test
                        """.trimIndent().toResponseBody(),
                    )
                "/title/variant/index.m3u8" -> {
                    assertEquals("test", request.url.queryParameter("signature"))
                    response.code(200).message("OK")
                        .body("#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"../secret.key\"\n#EXTINF:5,\nsegment.ts\n".toResponseBody())
                }
                "/title/secret.key" -> response.code(200).message("OK").body("key".toResponseBody())
                "/title/captions.ass" -> response.code(200).message("OK").body(
                    "[Events]\nFormat: Layer, Start, End, Text\nDialogue: 0,0:00:02.30,0:00:04.25,Hello".toResponseBody(),
                )
                "/title/variant/segment.ts" -> {
                    assertEquals("bytes=2-4", request.header("Range"))
                    response.code(206).message("Partial Content")
                        .header("Content-Range", "bytes 2-4/10").body("234".toResponseBody())
                }
                else -> error("Unexpected upstream path ${request.url.encodedPath}")
            }.build()
        }.build()
        val relay = CastHlsRelay(
            InetAddress.getByName("127.0.0.1"), master, mapOf("Referer" to provider), upstream, Call::execute, "en",
        )
        val receiver = OkHttpClient()
        relay.start(2_000, true)
        try {
            val base = relay.url.toHttpUrl()
            val masterPlaylist = receiver.get(base.toString()).use {
                assertEquals("*", it.header("Access-Control-Allow-Origin"))
                it.body.string()
            }
            assertFalse(masterPlaylist.contains("signature"))
            assertFalse(masterPlaylist.contains("""LANGUAGE="ja""""))
            assertTrue(masterPlaylist.contains("""LANGUAGE="en""""))
            assertTrue(masterPlaylist.contains("DEFAULT=YES,AUTOSELECT=YES"))
            val variant = masterPlaylist.lineSequence().first { it.startsWith("/") }
            val mediaPlaylist = receiver.get(base.resolve(variant).toString()).use { it.body.string() }
            val key = mediaPlaylist.substringAfter("URI=\"").substringBefore('"')
            val segment = mediaPlaylist.lineSequence().first { it.startsWith("/") }
            receiver.get(base.resolve(key).toString()).use { assertEquals("key", it.body.string()) }
            receiver.get(base.resolve(segment).toString(), "bytes=2-4").use {
                assertEquals(206, it.code)
                assertEquals("bytes 2-4/10", it.header("Content-Range"))
                assertEquals("234", it.body.string())
            }
            receiver.get(base.resolve("/unregistered").toString()).use { assertEquals(404, it.code) }
            val subtitles = PlaybackSubtitle("https://cdn.example/title/captions.ass", "English", SubtitleFormat.ASS, "en")
            receiver.get(checkNotNull(relay.subtitleUrl(subtitles))).use {
                assertEquals("*", it.header("Access-Control-Allow-Origin"))
                assertEquals("text/vtt; charset=utf-8", it.header("Content-Type"))
                assertEquals("WEBVTT\n\n00:00:02.300 --> 00:00:04.250\nHello\n\n", it.body.string())
            }
        } finally {
            relay.stop()
        }
    }

    private fun OkHttpClient.get(url: String, range: String? = null): Response {
        val request = Request.Builder().url(url).header("Origin", "https://receiver.example").apply {
            range?.let { header("Range", it) }
        }.build()
        return newCall(request).execute()
    }
}
