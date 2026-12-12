package com.kl3jvi.animity.ui.fragments.profile.my

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.domain.repositories.ProfileRepository
import com.kl3jvi.animity.utils.mapToUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi

@ExperimentalCoroutinesApi
@HiltViewModel
class ProfileViewModel
@Inject
constructor(
    profileRepository: ProfileRepository,
    localStorage: PersistenceRepository,
    ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    val profileData =
        profileRepository
            .getProfileData(localStorage.aniListUserId?.toInt())
            .mapToUiState(viewModelScope)
}
