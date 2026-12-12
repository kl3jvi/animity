package com.kl3jvi.animity.data.repository

import android.os.SystemClock
import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.data.mapper.withGenreRows
import com.kl3jvi.animity.data.model.ui_models.HomeData
import com.kl3jvi.animity.data.model.ui_models.VersionInfo
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.data.network.general.UpdateClient
import com.kl3jvi.animity.domain.repositories.HomeRepository
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.type.MediaSeason
import com.kl3jvi.animity.utils.logError
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

@Singleton
class HomeRepositoryImpl
@Inject
constructor(
    private val aniListGraphQlClient: AniListGraphQlClient,
    private val updateClient: UpdateClient,
    private val ioDispatcher: CoroutineDispatcher,
    private val localStorage: PersistenceRepository,
) : HomeRepository {
    /** The last complete page, for whose token, and when; Home, Search and See all share it. */
    private class Cached(val token: String?, val at: Long, val home: HomeData)

    @Volatile private var cached: Cached? = null

    /**
     * Emits the page, then again with the viewer's genre rows once they load. A page loaded in the
     * last [CACHE_MS] for the same account is reused, to stay well under AniList's rate limit.
     */
    override fun getHomeData() =
        flow {
            val token = localStorage.bearerToken
            cached?.takeIf { it.token == token && SystemClock.elapsedRealtime() - it.at < CACHE_MS }?.let {
                emit(it.home)
                return@flow
            }
            val (season, year) = currentSeason()
            val response = aniListGraphQlClient.getHomeData(season, year)
            var home = response.convert()
            emit(home)
            if (home.favouriteGenres.isNotEmpty()) {
                // The page is already up; a failed genre query just leaves those rows out.
                runCatching { aniListGraphQlClient.getHomeGenres(home.favouriteGenres) }
                    .onSuccess {
                        home = home.withGenreRows(it)
                        emit(home)
                    }.onFailure(::logError)
            }
            // A page AniList only partly answered isn't kept, so the next visit asks again.
            if (!response.hasErrors()) cached = Cached(token, SystemClock.elapsedRealtime(), home)
        }.combine(getUpdateInfo()) { homeData, updateInfo ->
            if (updateInfo?.Animity != null) {
                homeData.copy(updateInfo = updateInfo)
            } else {
                homeData
            }
        }.flowOn(ioDispatcher)

    override fun getUpdateInfo(): Flow<VersionInfo?> =
        flow {
            emit(updateClient.getUpdateInfo())
        }.catch {
            logError(it)
            emit(VersionInfo(null))
        }

    private companion object {
        const val CACHE_MS = 5 * 60_000L
    }

    /** AniList's seasons run Jan–Mar (winter), Apr–Jun, Jul–Sep and Oct–Dec (fall). */
    private fun currentSeason(): Pair<MediaSeason, Int> {
        val now = Calendar.getInstance()
        val season =
            when (now.get(Calendar.MONTH)) {
                in Calendar.JANUARY..Calendar.MARCH -> MediaSeason.WINTER
                in Calendar.APRIL..Calendar.JUNE -> MediaSeason.SPRING
                in Calendar.JULY..Calendar.SEPTEMBER -> MediaSeason.SUMMER
                else -> MediaSeason.FALL
            }
        return season to now.get(Calendar.YEAR)
    }
}
