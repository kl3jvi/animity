package com.kl3jvi.animity.domain.repositories

import androidx.paging.PagingData
import com.kl3jvi.animity.data.enums.SortType
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.repository.SearchResult
import kotlinx.coroutines.flow.Flow

interface SearchRepository {
    fun fetchAniListSearchData(
        query: String,
        sortType: List<SortType>,
    ): Flow<PagingData<AniListMedia>>

    fun fetchAniListUsers(query: String): Flow<PagingData<User>>

    fun fetchSearchDataCombined(
        query: String,
        sortType: List<SortType>,
    ): Flow<PagingData<SearchResult>>
}
