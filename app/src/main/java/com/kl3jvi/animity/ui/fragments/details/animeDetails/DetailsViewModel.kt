package com.kl3jvi.animity.ui.fragments.details.animeDetails

import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.exception.ApolloException
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.data.donation.DownloadUnlock
import com.kl3jvi.animity.extensions.ExtensionManager
import com.kl3jvi.animity.data.donation.UnlockStatus
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.domain.model.FuzzyDate
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.domain.model.MediaStatusAnimity
import com.kl3jvi.animity.domain.model.edited
import com.kl3jvi.animity.domain.repositories.DetailsRepository
import com.kl3jvi.animity.domain.repositories.DownloadRepository
import com.kl3jvi.animity.domain.repositories.ListSyncRepository
import com.kl3jvi.animity.domain.repositories.UserRepository
import com.kl3jvi.animity.settings.Settings
import com.kl3jvi.animity.ui.fragments.base.SafeViewModel
import com.kl3jvi.animity.utils.ifChanged
import com.kl3jvi.animity.utils.logError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

@ExperimentalCoroutinesApi
@HiltViewModel
class DetailsViewModel
@Inject
constructor(
    private val detailsRepository: DetailsRepository,
    private val userRepository: UserRepository,
    private val downloadRepository: DownloadRepository,
    private val ioDispatcher: CoroutineDispatcher,
    private val listSync: ListSyncRepository,
    private val analytics: Analytics,
    private val downloadUnlock: DownloadUnlock,
    private val extensionManager: ExtensionManager,
    settings: Settings,
) : SafeViewModel() {

    val passedAniListMedia = MutableStateFlow(AniListMedia())

    private val _listEntry = MutableStateFlow<ListEntry?>(null)

    /** The viewer's AniList entry: as loaded with the details, then as edited or synced since. */
    val listEntry: StateFlow<ListEntry?> = _listEntry

    private val _listEvents = Channel<ListEvent>(Channel.BUFFERED)
    val listEvents = _listEvents.receiveAsFlow()

    /** Episodes up to this number are watched according to AniList. */
    private val watchedUpTo = _listEntry.map { it?.progress ?: 0 }.distinctUntilChanged()
    val reverseState = MutableStateFlow(false)
    val media: StateFlow<AniListMedia> =
        passedAniListMedia.flatMapLatest { seed ->
            if (seed.idAniList == 0) {
                flow {}
            } else {
                detailsRepository.fullMedia(seed.idAniList).map { it ?: seed }
            }
        }.stateIn(viewModelScope, SharingStarted.Lazily, AniListMedia())
    private val episodeBreakdownSettings =
        settings.episodeBreakDown
            .removePrefix("\"")
            .removeSuffix("\"")
            .toIntOrNull() ?: 30

    /** Without one, nothing can list or play episodes: the app is an AniList client only. */
    val hasExtensions: Boolean get() = extensionManager.installed.isNotEmpty()

    // Reloads when extensions are installed or removed, so coming back from that screen shows them.
    val episodeList: StateFlow<EpisodeListUiState> =
        media.filter { it.idAniList != 0 }.combine(
            extensionManager.state.map { state -> state.installed }.distinctUntilChanged(),
        ) { media, _ -> media }.flatMapLatest { media ->
            detailsRepository.fetchEpisodeList(media)
                .catch { error ->
                    logError(error)
                    emit(emptySequence())
                }
                .combine(watchedUpTo) { episodes, watched ->
                    episodes.map { it.markedWatched(watched) }
                }
                .map { episodes ->
                    val chunks = episodesWithOfficialLinks(episodes.toList(), media.streamingEpisode.orEmpty())
                        .chunked(episodeBreakdownSettings)
                    EpisodeListUiState.Success(
                        episodeChunks = chunks,
                        chunkTitles = chunks.map {
                            "Episodes ${it.first().getEpisodeNumberOnly() ?: "-"} - ${it.last().getEpisodeNumberOnly() ?: "-"}"
                        },
                    )
                }
        }.flowOn(ioDispatcher)
            .stateIn(
                viewModelScope,
                SharingStarted.Lazily,
                EpisodeListUiState.Loading,
            )

    // After every property above: the initializer reads media and _listEntry.
    init {
        media.filter { it.idAniList != 0 }
            .onEach { _listEntry.value = it.listEntry }
            .launchIn(viewModelScope)
    }

    /** Toggles the anime's AniList favourite; [added] is the new state, for analytics. */
    fun updateAnimeFavorite(added: Boolean) {
        analytics.favorite(media.value.idAniList, added)
        passedAniListMedia.flatMapLatest { media ->
            userRepository.markAnimeAsFavorite(media.idAniList)
                .ifChanged()
                .catch { error -> logError(error) }
        }.launchIn(viewModelScope + coroutineErrorHandler + ioDispatcher)
    }

    fun observeDownloads(animeId: Int) = downloadRepository.observeEpisodes(animeId)

    private val _unlockPrompt = Channel<Unit>(Channel.CONFLATED)

    /** Fires when a download is tapped before the donation unlock. */
    val unlockPrompt = _unlockPrompt.receiveAsFlow()

    fun downloadEpisode(episodeModel: EpisodeModel, aniListMedia: AniListMedia) {
        if (downloadUnlock.isUnlocked) return startDownload(episodeModel, aniListMedia)
        // The local flag is lost on a reinstall or a new phone; the server still knows the account.
        viewModelScope.launch {
            if (downloadUnlock.status() == UnlockStatus.Unlocked) {
                startDownload(episodeModel, aniListMedia)
            } else {
                _unlockPrompt.send(Unit)
            }
        }
    }

    suspend fun unlockStatus(): UnlockStatus = downloadUnlock.status()

    private fun startDownload(episodeModel: EpisodeModel, aniListMedia: AniListMedia) {
        analytics.download(aniListMedia.idAniList, episodeModel.getEpisodeNumberOnly())
        downloadRepository.downloadAnime(episodeModel, aniListMedia)
    }

    /**
     * Saves a My List edit. The screen shows the edit right away and goes back to the previous
     * entry if AniList rejects it.
     */
    fun saveListEntry(
        status: MediaStatusAnimity,
        progress: Int,
        score: Int,
    ) {
        val anime = media.value
        val previous = _listEntry.value
        val edited =
            (previous ?: ListEntry()).edited(status, progress, score, anime.episodes, FuzzyDate.today())
        analytics.listSave(anime.idAniList, status.name)
        updateList(previous, optimistic = edited, event = ListEvent.Saved) {
            listSync.save(anime.idAniList, edited)
        }
    }

    fun removeFromList() {
        val previous = _listEntry.value ?: return
        analytics.listRemove(media.value.idAniList)
        updateList(previous, optimistic = null, event = ListEvent.Removed) {
            listSync.remove(previous.id)
            null
        }
    }

    /** Reloads the entry, e.g. after the player marked an episode watched. */
    fun refreshListEntry() {
        val id = media.value.idAniList.takeIf { it != 0 } ?: return
        viewModelScope.launch {
            detailsRepository.fullMedia(id).first()?.let { _listEntry.value = it.listEntry }
        }
    }

    private fun updateList(
        previous: ListEntry?,
        optimistic: ListEntry?,
        event: ListEvent,
        call: suspend () -> ListEntry?,
    ) {
        _listEntry.value = optimistic
        viewModelScope.launch {
            try {
                _listEntry.value = call()
                _listEvents.send(event)
            } catch (e: ApolloException) {
                logError(e)
                _listEntry.value = previous
                _listEvents.send(ListEvent.Failed)
            }
        }
    }
}

enum class ListEvent { Saved, Removed, Failed }

sealed interface EpisodeListUiState {
    data object Loading : EpisodeListUiState

    data object Error : EpisodeListUiState

    data class Success(
        val episodeChunks: List<List<EpisodeModel>>,
        val chunkTitles: List<String>,
    ) : EpisodeListUiState
}

// A full progress bar for episodes AniList counts as watched, kept if local progress is higher.
private fun EpisodeModel.markedWatched(watchedUpTo: Int): EpisodeModel {
    val number = getEpisodeNumberOnly() ?: return this
    return if (number <= watchedUpTo && percentage < 100) copy(percentage = 100) else this
}
