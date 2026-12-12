package com.kl3jvi.animity.domain.repositories

import com.kl3jvi.animity.domain.model.AiringInfo
import com.kl3jvi.animity.domain.model.WeekName
import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    fun airingSchedule(): Flow<Map<WeekName, List<AiringInfo>>>
}
