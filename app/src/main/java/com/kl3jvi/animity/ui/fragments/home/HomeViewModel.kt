package com.kl3jvi.animity.ui.fragments.home

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.exception.ApolloException
import com.kl3jvi.animity.domain.model.ContinueWatching
import com.kl3jvi.animity.domain.repositories.HomeRepository
import com.kl3jvi.animity.domain.repositories.ListSyncRepository
import com.kl3jvi.animity.utils.logError
import com.kl3jvi.animity.utils.mapToUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

@HiltViewModel
class HomeViewModel
@Inject
constructor(
    homeRepository: HomeRepository,
    private val listSync: ListSyncRepository,
    ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    val homeDataUiState =
        homeRepository.getHomeData()
            .mapToUiState(viewModelScope + ioDispatcher)

    private val _continueWatching = MutableStateFlow<List<ContinueWatching>>(emptyList())

    /** The viewer's Watching and Rewatching anime; kept separate so it can refresh on its own. */
    val continueWatching: StateFlow<List<ContinueWatching>> = _continueWatching

    private var lastContinueWatchingRefresh = 0L

    /**
     * Reloads Continue Watching, e.g. on returning from the player; keeps the old row offline.
     * Home resumes on every tab switch, so this asks AniList at most every [REFRESH_GAP_MS].
     */
    fun refreshContinueWatching() {
        val now = SystemClock.elapsedRealtime()
        if (lastContinueWatchingRefresh != 0L && now - lastContinueWatchingRefresh < REFRESH_GAP_MS) return
        lastContinueWatchingRefresh = now
        viewModelScope.launch {
            try {
                _continueWatching.value = listSync.continueWatching()
            } catch (e: ApolloException) {
                logError(e)
            }
        }
    }

    private companion object {
        const val REFRESH_GAP_MS = 30_000L
    }
}
