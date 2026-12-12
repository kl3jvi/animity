package com.kl3jvi.animity.ui.fragments.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kl3jvi.animity.domain.model.AiringInfo
import com.kl3jvi.animity.domain.model.WeekName
import com.kl3jvi.animity.domain.repositories.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ScheduleViewModel
@Inject
constructor(
    scheduleRepository: ScheduleRepository,
) : ViewModel() {
    val airingAnimeSchedule: StateFlow<Map<WeekName, List<AiringInfo>>> =
        scheduleRepository.airingSchedule().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyMap(),
        )
}
