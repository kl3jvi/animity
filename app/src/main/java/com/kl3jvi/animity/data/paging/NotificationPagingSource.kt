package com.kl3jvi.animity.data.paging

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.NotificationsQuery
import com.kl3jvi.animity.data.enums.PagingDataItem
import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient

class NotificationPagingSource(
    private val apiClient: AniListGraphQlClient,
) : AniListPagingSource<PagingDataItem, NotificationsQuery.Data>() {
    override suspend fun fetch(page: Int): ApolloResponse<NotificationsQuery.Data> {
        return apiClient.getNotifications(page)
    }

    override fun convert(response: ApolloResponse<NotificationsQuery.Data>): List<PagingDataItem> {
        return response.data?.convert()
            ?: emptyList()
    }

    override fun hasNextPage(response: ApolloResponse<NotificationsQuery.Data>): Boolean {
        return response.data?.page?.pageInfo?.hasNextPage == true
    }
}
