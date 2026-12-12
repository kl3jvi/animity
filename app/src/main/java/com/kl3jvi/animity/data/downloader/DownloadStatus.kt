package com.kl3jvi.animity.data.downloader

import com.kl3jvi.animity.data.model.ui_models.LocalEpisode
import com.kl3jvi.animity.domain.model.EpisodeDownload
import kotlin.math.roundToInt

internal fun LocalEpisode.toDownloadStatus(
    indexedState: DownloadState?,
    indexedUrl: String?,
    progress: Float?,
    operation: DownloadState?,
    initialized: Boolean,
    waiting: Boolean,
): EpisodeDownload? {
    if (initialized && indexedState == null && operation == null && state == DownloadState.STATE_REMOVING) {
        return null
    }
    val displayState = operation ?: when {
        indexedState == DownloadState.STATE_QUEUED && waiting -> DownloadState.STATE_WAITING
        indexedState != null -> indexedState
        state == DownloadState.STATE_FAILED || initialized -> DownloadState.STATE_FAILED
        else -> DownloadState.STATE_QUEUED
    }
    return EpisodeDownload(
        episodeUrl,
        episodeNumber,
        displayState,
        progress?.takeIf { it in 0f..100f }?.roundToInt(),
        indexedUrl?.takeIf { displayState == DownloadState.STATE_COMPLETED },
    )
}
