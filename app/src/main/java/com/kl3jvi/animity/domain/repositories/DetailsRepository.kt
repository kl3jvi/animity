package com.kl3jvi.animity.domain.repositories

import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.AniListMedia
import kotlinx.coroutines.flow.Flow

interface DetailsRepository {
    fun fetchEpisodeList(media: AniListMedia): Flow<Sequence<EpisodeModel>>

    fun fullMedia(id: Int): Flow<AniListMedia?>
}
