package com.kl3jvi.animity.data.repository

import android.util.Log
import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.domain.model.AiringInfo
import com.kl3jvi.animity.domain.model.WeekName
import com.kl3jvi.animity.domain.model.WeekName.Companion.currentWeekRange
import com.kl3jvi.animity.domain.model.WeekName.Companion.fromEpochSeconds
import com.kl3jvi.animity.domain.repositories.ScheduleRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class ScheduleRepositoryImpl
@Inject
constructor(
    private val aniListGraphQlClient: AniListGraphQlClient,
    private val ioDispatcher: CoroutineDispatcher,
) : ScheduleRepository {
    override fun airingSchedule(): Flow<Map<WeekName, List<AiringInfo>>> =
        flow {
            emit(loadWeek())
        }.flowOn(ioDispatcher)

    private suspend fun loadWeek(): Map<WeekName, List<AiringInfo>> {
        val (startTime, endTime) = currentWeekRange()
        val airing = mutableListOf<AiringInfo>()
        var page = 1
        while (page <= MAX_PAGES) {
            try {
                val response = aniListGraphQlClient.getAiringAnimeForDate(startTime, endTime, page)
                airing += response.convert()
                if (response.data?.Page?.pageInfo?.hasNextPage != true) break
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("Schedule", error.message.orEmpty())
                break
            }
            page++
        }
        val grouped = airing.filter { it.airsAt != null }.groupBy { fromEpochSeconds(it.airsAt!!) }
        return WeekName.entries.associateWith { day -> grouped[day].orEmpty() }
    }

    private companion object {
        const val MAX_PAGES = 4
    }
}
