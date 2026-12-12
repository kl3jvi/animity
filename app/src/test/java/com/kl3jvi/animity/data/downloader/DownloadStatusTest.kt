package com.kl3jvi.animity.data.downloader

import com.kl3jvi.animity.data.model.ui_models.LocalEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadStatusTest {
    private val episode = LocalEpisode("https://example.test/episode", 7, "2", DownloadState.STATE_QUEUED)
    private val manifest = "https://example.test/stream.m3u8"

    @Test
    fun onlyCompletedDownloadsExposeAnOfflineUrl() {
        for (state in DownloadState.entries) {
            val result = episode.toDownloadStatus(state, manifest, 53.6f, null, initialized = true, waiting = false)
            assertNotNull(result)
            assertEquals(state, result?.state)
            assertEquals(54, result?.percent)
            assertEquals(manifest.takeIf { state == DownloadState.STATE_COMPLETED }, result?.cachedUrl)
        }
    }

    @Test
    fun waitingPauseAndUnknownProgressArePreserved() {
        val waiting = episode.toDownloadStatus(
            DownloadState.STATE_QUEUED, manifest, -1f, null, initialized = true, waiting = true,
        )
        assertEquals(DownloadState.STATE_WAITING, waiting?.state)
        assertNull(waiting?.percent)
        val paused = episode.toDownloadStatus(
            DownloadState.STATE_STOPPED, manifest, 12f, null, initialized = true, waiting = true,
        )
        assertEquals(DownloadState.STATE_STOPPED, paused?.state)
        assertEquals(12, paused?.percent)
    }

    @Test
    fun interruptedEnqueueIsRetryableAndRemovedDownloadsDisappear() {
        val failed = episode.toDownloadStatus(null, null, null, null, initialized = true, waiting = false)
        assertEquals(DownloadState.STATE_FAILED, failed?.state)
        val pending = episode.toDownloadStatus(
            null, null, null, DownloadState.STATE_RESOLVING, initialized = true, waiting = false,
        )
        assertEquals(DownloadState.STATE_RESOLVING, pending?.state)
        val removing = episode.copy(state = DownloadState.STATE_REMOVING)
        assertNull(removing.toDownloadStatus(null, null, null, null, initialized = true, waiting = false))
    }
}
