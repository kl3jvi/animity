package com.kl3jvi.animity.ui.activities.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kl3jvi.animity.data.model.ui_models.EpisodeEntity
import com.kl3jvi.animity.domain.model.EpisodeLookup
import com.kl3jvi.animity.domain.model.PlaybackSource
import com.kl3jvi.animity.domain.repositories.PlayerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@HiltViewModel
@ExperimentalCoroutinesApi
class PlayerViewModel
@Inject
constructor(
    private val playerRepository: PlayerRepository,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    fun upsertEpisode(episodeEntity: EpisodeEntity) {
        viewModelScope.launch(ioDispatcher) { playerRepository.upsertEpisode(episodeEntity) }
    }

    /** Loads where the viewer stopped; an episode watched to the end starts over. */
    suspend fun getPlaybackPosition(episodeUrl: String): Long {
        val saved = playerRepository.savedProgress(episodeUrl) ?: return 0
        val finished = saved.duration > 0 && saved.watchedDuration >= saved.duration * FINISHED_FRACTION
        return if (finished) 0 else saved.watchedDuration
    }

    fun saveProgress(
        episodeUrl: String,
        aniListId: Int,
        position: Long,
        duration: Long,
    ) = upsertEpisode(EpisodeEntity(episodeUrl, aniListId, position, duration))

    fun episodeSources(passedEpisodeUrl: String, lookup: EpisodeLookup?): Flow<List<PlaybackSource>> {
        return playerRepository.getPlaybackSources(url = passedEpisodeUrl, lookup = lookup)
    }
}

/** Share of an episode after which it counts as watched (end credits are usually skipped). */
const val WATCHED_FRACTION = 0.85

private const val FINISHED_FRACTION = 0.95
