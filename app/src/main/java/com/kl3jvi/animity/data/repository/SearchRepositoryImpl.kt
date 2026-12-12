package com.kl3jvi.animity.data.repository

import androidx.paging.Pager
import androidx.paging.PagingData
import com.kl3jvi.animity.data.enums.SortType
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.data.paging.aniListPagingConfig
import com.kl3jvi.animity.data.paging.CombinedSearchPagingSource
import com.kl3jvi.animity.data.paging.SearchAniListPagingSource
import com.kl3jvi.animity.data.paging.SearchUsersPagingSource
import com.kl3jvi.animity.domain.repositories.SearchRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn

@Singleton
class SearchRepositoryImpl
@Inject
constructor(
    private val apiClient: AniListGraphQlClient,
    private val ioDispatcher: CoroutineDispatcher,
) : SearchRepository {
    override fun fetchAniListSearchData(
        query: String,
        sortType: List<SortType>,
    ): Flow<PagingData<AniListMedia>> {
        return Pager(
            config = aniListPagingConfig(NETWORK_PAGE_SIZE),
            pagingSourceFactory = { SearchAniListPagingSource(apiClient, query, sortType) },
        ).flow.flowOn(ioDispatcher)
    }

    override fun fetchAniListUsers(query: String): Flow<PagingData<User>> {
        return Pager(
            config = aniListPagingConfig(NETWORK_PAGE_SIZE),
            pagingSourceFactory = { SearchUsersPagingSource(apiClient, query) },
        ).flow.flowOn(ioDispatcher)
    }

    override fun fetchSearchDataCombined(
        query: String,
        sortType: List<SortType>,
    ): Flow<PagingData<SearchResult>> {
        return Pager(
            config = aniListPagingConfig(NETWORK_PAGE_SIZE),
            pagingSourceFactory = { CombinedSearchPagingSource(apiClient, query, sortType) },
        ).flow.flowOn(ioDispatcher).catch { emit(PagingData.empty()) }
    }

    companion object {
        const val NETWORK_PAGE_SIZE = 50
    }
}

sealed interface SearchResult {
    data class Media(val media: AniListMedia) : SearchResult

    data class User(val user: com.kl3jvi.animity.data.model.ui_models.User) : SearchResult
}
