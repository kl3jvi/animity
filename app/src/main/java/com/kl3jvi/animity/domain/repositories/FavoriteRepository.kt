package com.kl3jvi.animity.domain.repositories

import androidx.paging.PagingData
import com.kl3jvi.animity.domain.model.AniListMedia
import kotlinx.coroutines.flow.Flow

interface FavoriteRepository {

    fun getFavoriteAnimesFromAniList(userId: Int?): Flow<PagingData<AniListMedia>>
}
