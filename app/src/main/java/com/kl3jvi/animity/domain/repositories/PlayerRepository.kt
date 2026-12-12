package com.kl3jvi.animity.domain.repositories

import com.kl3jvi.animity.data.model.ui_models.EpisodeEntity
import com.kl3jvi.animity.domain.model.EpisodeLookup
import com.kl3jvi.animity.domain.model.PlaybackSource
import kotlinx.coroutines.flow.Flow

interface PlayerRepository {
    fun getPlaybackSources(
        header: Map<String, String> = emptyMap(),
        url: String,
        lookup: EpisodeLookup? = null,
    ): Flow<List<PlaybackSource>>

    suspend fun upsertEpisode(episodeEntity: EpisodeEntity)

    /** Saved progress for [episodeUrl], or null when it was never played. */
    suspend fun savedProgress(episodeUrl: String): EpisodeEntity?
}
