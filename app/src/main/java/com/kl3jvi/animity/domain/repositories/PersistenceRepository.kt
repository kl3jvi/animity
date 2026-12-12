package com.kl3jvi.animity.domain.repositories

import com.kl3jvi.animity.data.model.ui_models.EpisodeEntity
import kotlinx.coroutines.flow.Flow

interface PersistenceRepository {
    suspend fun insertEpisode(episodeEntity: EpisodeEntity)

    suspend fun updateEpisode(episodeEntity: EpisodeEntity)

    suspend fun getEpisodeContent(episodeUrl: String): Flow<EpisodeEntity>

    suspend fun isEpisodeOnDatabase(episodeUrl: String): Boolean

    var expiration: Int?
    var bearerToken: String?
    var aniListUserId: String?
    var dns: Int?

    /** Forgets the signed-in AniList account; app settings and onboarding state stay. */
    fun clearSession()
}
