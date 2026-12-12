package com.kl3jvi.animity.ui.activities.main

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kl3jvi.animity.domain.repositories.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@ExperimentalCoroutinesApi
@HiltViewModel
class MainViewModel
@Inject
constructor(
    private val userRepository: UserRepository,
    ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    operator fun invoke() = Unit

    /** Signed-in user's avatar, shown in the home top bar. */
    val avatarUrl = MutableStateFlow<String?>(null)

    /** Forgets the AniList session; settings and onboarding state stay. */
    fun logOut() = userRepository.clearSession()

    init {
        viewModelScope.launch(ioDispatcher) {
            launch { getUserSession() }
        }
    }

    private fun getUserSession() {
        userRepository.getSessionForUser()
            .catch { Log.e("MainViewModel", "Error getting user session") }
            .onEach { data ->
                if (!data.hasErrors()) {
                    userRepository.setAniListUserId(data.data?.viewer?.id.toString())
                    avatarUrl.value = data.data?.viewer?.avatar?.medium
                } else {
                    Log.e("MainViewModel", "Error getting user session")
                }
            }.launchIn(viewModelScope)
    }
}
