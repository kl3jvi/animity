package com.kl3jvi.animity.data.paging

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.FavoritesAnimeQuery
import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient

class FavoritesPagingSource(
    private val apiClient: AniListGraphQlClient,
    private val userId: Int?,
) : AniListPagingSource<AniListMedia, FavoritesAnimeQuery.Data>() {
    override suspend fun fetch(page: Int): ApolloResponse<FavoritesAnimeQuery.Data> {
        return apiClient.getFavoriteAnimes(userId, page)
    }

    override fun convert(response: ApolloResponse<FavoritesAnimeQuery.Data>): List<AniListMedia> {
        return response.convert()
    }

    override fun hasNextPage(response: ApolloResponse<FavoritesAnimeQuery.Data>): Boolean {
        return response.data?.user?.favourites?.anime?.pageInfo?.hasNextPage == true
    }
}
