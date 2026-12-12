package com.kl3jvi.animity.data.paging

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.SearchAnimeQuery
import com.kl3jvi.animity.data.enums.SortType
import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient

class SearchAniListPagingSource(
    private val apiClient: AniListGraphQlClient,
    private val query: String,
    private val sortType: List<SortType>,
) : AniListPagingSource<AniListMedia, SearchAnimeQuery.Data>() {
    override suspend fun fetch(page: Int): ApolloResponse<SearchAnimeQuery.Data> {
        return apiClient.fetchSearchAniListData(query, page, sortType.map(SortType::toMediaSort))
    }

    override fun convert(response: ApolloResponse<SearchAnimeQuery.Data>): List<AniListMedia> {
        return response.data?.convert() ?: emptyList()
    }

    override fun hasNextPage(response: ApolloResponse<SearchAnimeQuery.Data>): Boolean {
        return response.data?.page?.pageInfo?.hasNextPage == true
    }
}
