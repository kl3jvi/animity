package com.kl3jvi.animity.data.network.anilist_service

import com.apollographql.apollo.ApolloCall
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Optional
import com.kl3jvi.animity.AiringQuery
import com.kl3jvi.animity.MediaDetailsQuery
import com.kl3jvi.animity.AnimeListCollectionQuery
import com.kl3jvi.animity.ContinueWatchingQuery
import com.kl3jvi.animity.DeleteMediaMutation
import com.kl3jvi.animity.FavoritesAnimeQuery
import com.kl3jvi.animity.GetFollowersListQuery
import com.kl3jvi.animity.HomeDataQuery
import com.kl3jvi.animity.HomeGenresQuery
import com.kl3jvi.animity.NotificationsQuery
import com.kl3jvi.animity.SaveListEntryMutation
import com.kl3jvi.animity.SearchAnimeQuery
import com.kl3jvi.animity.SearchUsersQuery
import com.kl3jvi.animity.SessionQuery
import com.kl3jvi.animity.ToggleFavouriteMutation
import com.kl3jvi.animity.ToggleFollowUserMutation
import com.kl3jvi.animity.TrendingMediaQuery
import com.kl3jvi.animity.UserQuery
import com.kl3jvi.animity.analytics.Performance
import com.kl3jvi.animity.data.mapper.toGraphQl
import com.kl3jvi.animity.data.mapper.toInput
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.data.network.kitsu.KitsuResponse
import com.kl3jvi.animity.data.network.kitsu.episodeListFromKitsu
import com.kl3jvi.animity.type.MediaSeason
import com.kl3jvi.animity.type.MediaSort
import com.kl3jvi.animity.utils.network.parsed
import com.kl3jvi.animity.utils.network.post
import javax.inject.Inject
import okhttp3.OkHttpClient

class AniListGraphQlClient
@Inject
constructor(
    private val apolloClient: ApolloClient,
    private val okHttpClient: OkHttpClient,
    private val performance: Performance,
) : AniListSync {
    // 1. Queries related to users:
    override suspend fun getHomeData(
        season: MediaSeason,
        seasonYear: Int,
    ) = performance.measureAndTrace("homeData") {
        apolloClient.query(HomeDataQuery(Optional.present(season), Optional.present(seasonYear))).executeOrThrow()
    }

    override suspend fun getHomeGenres(genres: List<String>) =
        performance.measureAndTrace("homeGenres") {
            apolloClient.query(
                HomeGenresQuery(
                    Optional.presentIfNotNull(genres.getOrNull(0)),
                    Optional.presentIfNotNull(genres.getOrNull(1)),
                ),
            ).executeOrThrow()
        }

    override suspend fun getSessionForUser() =
        performance.measureAndTrace("sessionUserData") {
            apolloClient.query(SessionQuery()).executeOrThrow()
        }

    override suspend fun getUserDataById(userId: Int?) =
        performance.measureAndTrace("userDataById") {
            apolloClient.query(UserQuery(Optional.presentIfNotNull(userId))).executeOrThrow()
        }

    override suspend fun fetchUsers(
        query: String,
        page: Int,
    ) = performance.measureAndTrace("fetchUsers") {
        apolloClient.query(
            SearchUsersQuery(
                Optional.presentIfNotNull(query),
                Optional.presentIfNotNull(page),
            ),
        ).executeOrThrow()
    }

    override suspend fun getUserData(id: Int?) =
        performance.measureAndTrace("getUserData") {
            apolloClient.query(UserQuery(Optional.Present(id))).executeOrThrow()
        }

    override suspend fun getNotifications(page: Int) =
        performance.measureAndTrace("getNotifications") {
            apolloClient.query(NotificationsQuery(Optional.Present(page))).executeOrThrow()
        }

    override suspend fun getFollowersAndFollowing(page: Int) =
        performance.measureAndTrace("getFollowersAndFollowing") {
            apolloClient.query(GetFollowersListQuery(page)).executeOrThrow()
        }

    // 2. Queries related to anime media:

    override suspend fun getAnimeListData(userId: Int?) =
        performance.measureAndTrace("getAnimeListData") {
            apolloClient.query(AnimeListCollectionQuery(Optional.presentIfNotNull(userId)))
                .executeOrThrow()
        }

    override suspend fun fetchSearchAniListData(
        query: String,
        page: Int,
        toMediaSort: List<MediaSort>,
    ) = performance.measureAndTrace("fetchSearchAniListData") {
        apolloClient.query(
            SearchAnimeQuery(
                Optional.presentIfNotNull(query),
                Optional.presentIfNotNull(page),
                Optional.present(toMediaSort),
            ),
        ).executeOrThrow()
    }

    override suspend fun getFavoriteAnimes(
        userId: Int?,
        page: Int?,
    ) = performance.measureAndTrace("getFavoriteAnimes") {
        apolloClient.query(
            FavoritesAnimeQuery(
                Optional.Present(userId),
                Optional.Present(page),
            ),
        ).executeOrThrow()
    }

    override suspend fun getTopTenTrending() =
        performance.measureAndTrace("getTopTenTrending") {
            apolloClient.query(TrendingMediaQuery()).executeOrThrow()
        }

    override suspend fun getAiringAnimeForDate(
        startDate: Int?,
        endDate: Int?,
        page: Int,
    ) = performance.measureAndTrace("getAiringAnimeForDate") {
        apolloClient.query(
            AiringQuery(
                Optional.present(startDate),
                Optional.present(endDate),
                Optional.present(page),
            ),
        ).executeOrThrow()
    }

    override suspend fun getMedia(id: Int) =
        performance.measureAndTrace("mediaDetails") {
            apolloClient.query(MediaDetailsQuery(Optional.present(id))).executeOrThrow()
        }

    // 3. Mutation related operations:

    override suspend fun markAnimeAsFavorite(animeId: Int?) =
        performance.measureAndTrace("markAnimeAsFavorite") {
            apolloClient.mutation(ToggleFavouriteMutation(Optional.Present(animeId))).executeOrThrow()
        }

    override suspend fun saveListEntry(
        mediaId: Int,
        entry: ListEntry,
    ) = performance.measureAndTrace("saveListEntry") {
        apolloClient.mutation(
            SaveListEntryMutation(
                mediaId = mediaId,
                status = Optional.present(entry.status.toGraphQl()),
                progress = Optional.present(entry.progress),
                scoreRaw = Optional.present(entry.score),
                repeat = Optional.present(entry.repeat),
                startedAt = Optional.presentIfNotNull(entry.startedAt?.toInput()),
                completedAt = Optional.presentIfNotNull(entry.completedAt?.toInput()),
            ),
        ).executeOrThrow()
    }

    override suspend fun deleteListEntry(entryId: Int) =
        performance.measureAndTrace("deleteListEntry") {
            apolloClient.mutation(DeleteMediaMutation(Optional.present(entryId))).executeOrThrow()
        }

    override suspend fun getContinueWatching(userId: Int) =
        performance.measureAndTrace("continueWatching") {
            apolloClient.query(ContinueWatchingQuery(userId)).executeOrThrow()
        }

    override suspend fun followUser(id: Int) =
        performance.measureAndTrace("followUser") {
            apolloClient.mutation(ToggleFollowUserMutation(Optional.present(id))).executeOrThrow()
        }

    override suspend fun getEpisodesFromKitsu(id: Int): Map<String, EpisodeModel> {
        val headers =
            mapOf(
                "Content-Type" to "application/json",
                "Accept" to "application/json",
                "Connection" to "keep-alive",
                "DNT" to "1",
                "Origin" to "https://kitsu.io",
            )
        try {
            val response =
                okHttpClient.post("https://kitsu.io/api/graphql", episodeListFromKitsu(id), headers)
                    .parsed<KitsuResponse>()
            return response.data?.lookupMapping?.episodes?.nodes
                ?.mapNotNull { ep ->
                    val episodeNumber = "Episode ${ep?.number ?: return@mapNotNull null}"
                    episodeNumber to
                        EpisodeModel(
                            episodeNumber = episodeNumber,
                            episodeUrl = "",
                            episodeName = ep.titles?.canonical.orEmpty(),
                            thumb = ep.thumbnail?.original?.url.orEmpty(),
                        )
                }
                ?.toMap()
                ?: emptyMap()
        } catch (e: Exception) {
            return emptyMap()
        }
    }
}

/**
 * Apollo 4+ returns network and HTTP failures in [ApolloResponse.exception] instead of throwing.
 * Callers here handle them as thrown [com.apollographql.apollo.exception.ApolloException]s.
 */
private suspend fun <D : Operation.Data> ApolloCall<D>.executeOrThrow(): ApolloResponse<D> =
    execute().also { response -> response.exception?.let { throw it } }
