package com.kl3jvi.animity.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation

abstract class AniListPagingSource<T : Any, R : Operation.Data> : PagingSource<Int, T>() {
    abstract suspend fun fetch(page: Int): ApolloResponse<R>

    abstract fun convert(response: ApolloResponse<R>): List<T>

    abstract fun hasNextPage(response: ApolloResponse<R>): Boolean

    override fun getRefreshKey(state: PagingState<Int, T>): Int? {
        val anchorPosition = state.anchorPosition ?: return null
        val page = state.closestPageToPosition(anchorPosition) ?: return null
        return page.prevKey?.plus(1) ?: page.nextKey?.minus(1)
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val page = params.key ?: STARTING_PAGE_INDEX
        return try {
            val response = fetch(page)
            if (response.data == null && !response.errors.isNullOrEmpty()) {
                return LoadResult.Error(IllegalStateException(response.errors!!.first().message))
            }
            val dataList = convert(response)
            LoadResult.Page(
                data = dataList,
                prevKey = if (page == STARTING_PAGE_INDEX) null else page - 1,
                nextKey = if (hasNextPage(response)) page + 1 else null,
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    companion object {
        const val STARTING_PAGE_INDEX = 1
    }
}
