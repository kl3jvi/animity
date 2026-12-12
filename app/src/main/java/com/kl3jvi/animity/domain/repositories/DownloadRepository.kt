package com.kl3jvi.animity.domain.repositories

import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.data.model.ui_models.LocalAnime
import com.kl3jvi.animity.domain.model.EpisodeDownload
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun observeAnimes(): Flow<List<LocalAnime>>
    fun observeEpisodes(animeId: Int): Flow<List<EpisodeDownload>>
    fun downloadAnime(episode: EpisodeModel, media: AniListMedia)
    fun retry(episodeUrl: String)
    fun setPaused(episodeUrl: String, paused: Boolean)
    fun remove(episodeUrl: String)
}
