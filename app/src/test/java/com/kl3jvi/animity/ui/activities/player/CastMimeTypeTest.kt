package com.kl3jvi.animity.ui.activities.player

import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CastMimeTypeTest {
    @Test
    fun detectsHlsFromThePathOfASignedUrl() {
        assertEquals(
            MimeTypes.APPLICATION_M3U8,
            castMimeType("https://media.example/episode.M3U8?token=example.mp4"),
        )
    }

    @Test
    fun sendsMimeTypesForProgressiveStreams() {
        assertEquals(MimeTypes.VIDEO_MP4, castMimeType("https://media.example/episode.mp4"))
        assertEquals(MimeTypes.VIDEO_WEBM, castMimeType("https://media.example/episode.webm"))
        assertEquals(MimeTypes.VIDEO_MP4, castMimeType("https://media.example/video?id=1"))
    }

    @Test
    fun excludesMediaTheCastDeviceCannotFetchFromThePhone() {
        assertNull(castMimeType("file:///data/episode.mp4"))
        assertNull(castMimeType("content://downloads/episode.mp4"))
    }
}
