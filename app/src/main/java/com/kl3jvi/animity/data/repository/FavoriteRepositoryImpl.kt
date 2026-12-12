package com.kl3jvi.animity.data.repository

import androidx.paging.Pager
import androidx.paging.PagingData
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.data.paging.FavoritesPagingSource
import com.kl3jvi.animity.data.paging.aniListPagingConfig
import com.kl3jvi.animity.domain.repositories.FavoriteRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

@ExperimentalCoroutinesApi
class FavoriteRepositoryImpl
@Inject
constructor(
    private val aniListGraphQlClient: AniListGraphQlClient,
    private val ioDispatcher: CoroutineDispatcher,
) : FavoriteRepository {
    override fun getFavoriteAnimesFromAniList(userId: Int?): Flow<PagingData<AniListMedia>> {
        return Pager(
            config = aniListPagingConfig(NETWORK_PAGE_SIZE),
            pagingSourceFactory = { FavoritesPagingSource(aniListGraphQlClient, userId) },
        ).flow.flowOn(ioDispatcher)
    }

    companion object {
        const val NETWORK_PAGE_SIZE = 50
    }
}
