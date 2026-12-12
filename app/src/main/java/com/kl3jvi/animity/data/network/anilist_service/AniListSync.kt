package com.kl3jvi.animity.data.network.anilist_service

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.AiringQuery
import com.kl3jvi.animity.AnimeListCollectionQuery
import com.kl3jvi.animity.ContinueWatchingQuery
import com.kl3jvi.animity.DeleteMediaMutation
import com.kl3jvi.animity.FavoritesAnimeQuery
import com.kl3jvi.animity.GetFollowersListQuery
import com.kl3jvi.animity.HomeDataQuery
import com.kl3jvi.animity.HomeGenresQuery
import com.kl3jvi.animity.MediaDetailsQuery
import com.kl3jvi.animity.NotificationsQuery
import com.kl3jvi.animity.SaveListEntryMutation
import com.kl3jvi.animity.SearchAnimeQuery
import com.kl3jvi.animity.SearchUsersQuery
import com.kl3jvi.animity.SessionQuery
import com.kl3jvi.animity.ToggleFavouriteMutation
import com.kl3jvi.animity.ToggleFollowUserMutation
import com.kl3jvi.animity.TrendingMediaQuery
import com.kl3jvi.animity.UserQuery
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.type.MediaSeason
import com.kl3jvi.animity.type.MediaSort

interface AniListSync {
    suspend fun getUserDataById(userId: Int?): ApolloResponse<UserQuery.Data>

    suspend fun getAnimeListData(userId: Int?): ApolloResponse<AnimeListCollectionQuery.Data>

    suspend fun fetchSearchAniListData(
        query: String,
        page: Int,
        toMediaSort: List<MediaSort>,
    ): ApolloResponse<SearchAnimeQuery.Data>

    suspend fun markAnimeAsFavorite(animeId: Int?): ApolloResponse<ToggleFavouriteMutation.Data>

    suspend fun getTopTenTrending(): ApolloResponse<TrendingMediaQuery.Data>

    suspend fun getFavoriteAnimes(
        userId: Int?,
        page: Int?,
    ): ApolloResponse<FavoritesAnimeQuery.Data>

    suspend fun getUserData(id: Int?): ApolloResponse<UserQuery.Data>

    suspend fun getSessionForUser(): ApolloResponse<SessionQuery.Data>

    suspend fun getNotifications(page: Int): ApolloResponse<NotificationsQuery.Data>

    /** Creates or updates the viewer's list entry; see [ListEntry] for what each field means. */
    suspend fun saveListEntry(
        mediaId: Int,
        entry: ListEntry,
    ): ApolloResponse<SaveListEntryMutation.Data>

    suspend fun deleteListEntry(entryId: Int): ApolloResponse<DeleteMediaMutation.Data>

    suspend fun getContinueWatching(userId: Int): ApolloResponse<ContinueWatchingQuery.Data>

    suspend fun getHomeData(
        season: MediaSeason,
        seasonYear: Int,
    ): ApolloResponse<HomeDataQuery.Data>

    suspend fun getHomeGenres(genres: List<String>): ApolloResponse<HomeGenresQuery.Data>

    suspend fun followUser(id: Int): ApolloResponse<ToggleFollowUserMutation.Data>

    suspend fun fetchUsers(
        query: String,
        page: Int,
    ): ApolloResponse<SearchUsersQuery.Data>

    suspend fun getFollowersAndFollowing(page: Int): ApolloResponse<GetFollowersListQuery.Data>

    suspend fun getAiringAnimeForDate(
        startDate: Int?,
        endDate: Int?,
        page: Int,
    ): ApolloResponse<AiringQuery.Data>

    suspend fun getMedia(id: Int): ApolloResponse<MediaDetailsQuery.Data>

    suspend fun getEpisodesFromKitsu(id: Int): Map<String, EpisodeModel>
}
