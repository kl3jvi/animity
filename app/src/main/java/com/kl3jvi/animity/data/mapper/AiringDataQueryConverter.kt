package com.kl3jvi.animity.data.mapper

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.AiringQuery
import com.kl3jvi.animity.domain.model.AiringInfo

fun ApolloResponse<AiringQuery.Data>.convert(): List<AiringInfo> {
    return this.data?.Page?.airingSchedules?.map {
        AiringInfo(
            airsAt = it?.airingAt,
            media = it?.media?.homeMedia?.convert(),
            episode = it?.episode,
        )
    }?.filter {
        it.media?.countryOfOrigin != "CN"
    } ?: emptyList()
}
