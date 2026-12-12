package com.kl3jvi.animity.domain.model

import com.kl3jvi.animity.data.downloader.DownloadState

data class EpisodeDownload(
    val episodeUrl: String,
    val episodeNumber: String,
    val state: DownloadState,
    val percent: Int?,
    val cachedUrl: String?,
)
