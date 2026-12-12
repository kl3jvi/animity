package com.kl3jvi.animity.domain.repositories

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.SessionQuery
import com.kl3jvi.animity.ToggleFavouriteMutation
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    val bearerToken: String?
    val isAuthenticated: Boolean
    val userId: String?
    val expiration: Int?

    fun setBearerToken(authToken: String?)

    fun setExpirationTime(expiration: Int)

    fun setAniListUserId(sync: String?)

    fun setProvider(provider: String)

    fun getSessionForUser(): Flow<ApolloResponse<SessionQuery.Data>>

    fun markAnimeAsFavorite(idAniList: Int?): Flow<ApolloResponse<ToggleFavouriteMutation.Data>>

    fun clearSession()
}
