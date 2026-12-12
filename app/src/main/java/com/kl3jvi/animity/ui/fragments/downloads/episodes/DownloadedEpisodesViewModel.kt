package com.kl3jvi.animity.ui.fragments.downloads.episodes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.kl3jvi.animity.domain.repositories.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class DownloadedEpisodesViewModel @Inject constructor(
    private val downloads: DownloadRepository,
    savedState: SavedStateHandle,
) : ViewModel() {
    val downloadedEpisodes = downloads.observeEpisodes(DownloadedEpisodesFragmentArgs.fromSavedStateHandle(savedState).animePassId)

    fun setPaused(url: String, paused: Boolean) = downloads.setPaused(url, paused)

    fun retry(url: String) = downloads.retry(url)

    fun remove(url: String) = downloads.remove(url)
}
