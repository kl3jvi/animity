package com.kl3jvi.animity.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.kl3jvi.animity.data.enums.SortType
import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.model.ui_models.UserAvatar
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.data.repository.SearchResult

internal sealed interface SearchKey {
    val page: Int

    data class Anime(override val page: Int) : SearchKey

    data class Users(override val page: Int, val lastAnimePage: Int) : SearchKey
}

internal class CombinedSearchPagingSource(
    private val apiClient: AniListGraphQlClient,
    private val query: String,
    private val sortType: List<SortType>,
) : PagingSource<SearchKey, SearchResult>() {
    override suspend fun load(params: LoadParams<SearchKey>): LoadResult<SearchKey, SearchResult> {
        val key = params.key ?: SearchKey.Anime(1)
        return try {
            when (key) {
                is SearchKey.Anime -> loadAnime(key.page)
                is SearchKey.Users -> loadUsers(key)
            }
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    private suspend fun loadAnime(page: Int): LoadResult.Page<SearchKey, SearchResult> {
        val response = apiClient.fetchSearchAniListData(query, page, sortType.map(SortType::toMediaSort))
        val media = response.data?.convert()?.map { SearchResult.Media(it) }.orEmpty()
        val hasNext = response.data?.page?.pageInfo?.hasNextPage == true
        if (media.isEmpty() && !hasNext) {
            return loadUsers(SearchKey.Users(page = 1, lastAnimePage = page - 1))
        }
        return LoadResult.Page(
            data = media,
            prevKey = if (page == 1) null else SearchKey.Anime(page - 1),
            nextKey = if (hasNext) SearchKey.Anime(page + 1) else SearchKey.Users(1, page),
        )
    }

    private suspend fun loadUsers(key: SearchKey.Users): LoadResult.Page<SearchKey, SearchResult> {
        val response = apiClient.fetchUsers(query, key.page)
        val users = response.data?.page?.users?.mapNotNull { userData ->
            userData?.let {
                SearchResult.User(
                    User(
                        userData.id,
                        userData.name,
                        userData.about.orEmpty(),
                        UserAvatar(userData.avatar?.large.orEmpty()),
                    ),
                )
            }
        }.orEmpty()
        val hasNext = response.data?.page?.pageInfo?.hasNextPage == true
        val prevKey = if (key.page == 1) {
            if (key.lastAnimePage >= 1) SearchKey.Anime(key.lastAnimePage) else null
        } else {
            SearchKey.Users(key.page - 1, key.lastAnimePage)
        }
        return LoadResult.Page(
            data = users,
            prevKey = prevKey,
            nextKey = if (hasNext) SearchKey.Users(key.page + 1, key.lastAnimePage) else null,
        )
    }

    override fun getRefreshKey(state: PagingState<SearchKey, SearchResult>): SearchKey? {
        val anchorPosition = state.anchorPosition ?: return null
        val loaded = state.closestPageToPosition(anchorPosition) ?: return null
        return when (loaded.data.firstOrNull()) {
            is SearchResult.Media -> {
                val previous = loaded.prevKey as? SearchKey.Anime
                SearchKey.Anime(previous?.page?.plus(1) ?: 1)
            }
            is SearchResult.User -> {
                val previousUsers = loaded.prevKey as? SearchKey.Users
                val lastAnimePage = previousUsers?.lastAnimePage
                    ?: (loaded.nextKey as? SearchKey.Users)?.lastAnimePage
                    ?: (loaded.prevKey as? SearchKey.Anime)?.page
                    ?: 0
                SearchKey.Users(previousUsers?.page?.plus(1) ?: 1, lastAnimePage)
            }
            null -> null
        }
    }
}
