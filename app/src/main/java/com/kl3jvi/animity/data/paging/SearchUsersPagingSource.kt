package com.kl3jvi.animity.data.paging

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.SearchUsersQuery
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.model.ui_models.UserAvatar
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient

class SearchUsersPagingSource(
    private val apiClient: AniListGraphQlClient,
    private val query: String,
) : AniListPagingSource<User, SearchUsersQuery.Data>() {
    override suspend fun fetch(page: Int): ApolloResponse<SearchUsersQuery.Data> {
        return apiClient.fetchUsers(query, page)
    }

    override fun convert(response: ApolloResponse<SearchUsersQuery.Data>): List<User> {
        return response.data?.page?.users?.mapNotNull { userData ->
            userData?.let {
                User(
                    userData.id,
                    userData.name,
                    userData.about.orEmpty(),
                    UserAvatar(
                        userData.avatar?.large.orEmpty(),
                    ),
                )
            }
        } ?: emptyList()
    }

    override fun hasNextPage(response: ApolloResponse<SearchUsersQuery.Data>): Boolean {
        return response.data?.page?.pageInfo?.hasNextPage == true
    }
}
