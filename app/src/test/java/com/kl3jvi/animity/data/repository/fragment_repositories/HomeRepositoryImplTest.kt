@file:OptIn(ApolloExperimental::class)

package com.kl3jvi.animity.data.repository.fragment_repositories

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.exception.ApolloNetworkException
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.kl3jvi.animity.HomeDataQuery
import com.kl3jvi.animity.domain.repositories.HomeRepository
import com.kl3jvi.animity.util.MainCoroutinesRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@ExperimentalCoroutinesApi
class HomeRepositoryImplTest {
    private lateinit var repository: HomeRepository
    private lateinit var apolloClient: ApolloClient


    @get:Rule
    val coroutinesRule = MainCoroutinesRule()

    @Before
    fun setup() {
        apolloClient =
            ApolloClient.Builder()
                .networkTransport(QueueTestNetworkTransport())
                .build()
//        repository = HomeRepositoryImpl(client, coroutinesRule.testDispatcher, parser)
    }

    @Test
    fun getHomeDataSuccessful() =
        runTest {
//        val mockData = HomeDataQuery.Data(
//            trendingAnime = trendingAnimeModel,
//            movies = moviesModel,
//            popularAnime = popularAnimeModel,
//            review = reviewModel
//        )
//        val testQuery = HomeDataQuery()
//        apolloClient.enqueueTestResponse(testQuery, mockData)
//        val actual = apolloClient.query(testQuery).execute().data!!
//        assertEquals(
//            mockData.movies?.media?.first()?.homeMedia?.id,
//            actual.movies?.media?.first()?.homeMedia?.id
//        )
        }

    @Test
    fun getHomeDataCatchError() =
        runTest {
            apolloClient.enqueueTestNetworkError()
            val response = apolloClient.query(HomeDataQuery()).execute()
            assertTrue(response.exception is ApolloNetworkException)
//        assertEquals(data?.movies?.media?.first()?.homeMedia?.id, Unit)
        }
}
