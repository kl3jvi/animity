package com.kl3jvi.animity.ui.fragments.downloads

import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.downloader.DownloadState

internal val DownloadState.label: Int
    get() = when (this) {
        DownloadState.STATE_QUEUED -> R.string.download_queued
        DownloadState.STATE_STOPPED -> R.string.download_paused
        DownloadState.STATE_DOWNLOADING -> R.string.download_running
        DownloadState.STATE_COMPLETED -> R.string.download_complete
        DownloadState.STATE_FAILED -> R.string.download_failed
        DownloadState.STATE_REMOVING -> R.string.download_removing
        DownloadState.STATE_RESTARTING -> R.string.download_restarting
        DownloadState.STATE_RESOLVING -> R.string.download_preparing
        DownloadState.STATE_WAITING -> R.string.download_waiting
        DownloadState.STATE_NOT_DOWNLOADED -> R.string.download
    }
