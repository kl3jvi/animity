package com.kl3jvi.animity.data.mapper

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.FavoritesAnimeQuery
import com.kl3jvi.animity.domain.model.AniListMedia

fun ApolloResponse<FavoritesAnimeQuery.Data>.convert(): List<AniListMedia> {
    return this.data
        ?.user
        ?.favourites
        ?.anime
        ?.edges
        ?.mapNotNull {
            it?.node
                ?.homeMedia
                ?.convert()
        } ?: emptyList()
}
