package com.kl3jvi.animity.data.repository

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import com.kl3jvi.animity.data.downloader.DownloadState
import com.kl3jvi.animity.data.downloader.Downloader
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.data.model.ui_models.LocalAnime
import com.kl3jvi.animity.data.model.ui_models.LocalEpisode
import com.kl3jvi.animity.data.downloader.toDownloadStatus
import com.kl3jvi.animity.domain.repositories.DownloadRepository
import com.kl3jvi.animity.domain.repositories.PlayerRepository
import com.kl3jvi.animity.persistence.LocalDownloadsDao
import com.kl3jvi.animity.persistence.LocalEpisodeDao
import com.kl3jvi.animity.utils.logError
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

@Singleton
@OptIn(UnstableApi::class)
class DownloadRepositoryImpl @Inject constructor(
    private val localDownloadsDao: LocalDownloadsDao,
    private val localEpisodeDao: LocalEpisodeDao,
    private val downloader: Downloader,
    private val playerRepository: PlayerRepository,
    private val ioDispatcher: CoroutineDispatcher,
) : DownloadRepository {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val operations = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    private val snapshots = downloader.snapshots
        .onEach { snapshot ->
            if (snapshot.initialized) {
                val ids = snapshot.downloads.mapTo(hashSetOf()) { it.request.id }
                val urls = snapshot.downloads.mapTo(hashSetOf()) { it.request.uri.toString() }
                localEpisodeDao.findByState(DownloadState.STATE_REMOVING).forEach { row ->
                    if (row.downloadId() !in operations.value && row.downloadId() !in ids && row.episodeUrl !in urls) {
                        localEpisodeDao.delete(row)
                    }
                }
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), null)

    override fun observeAnimes() =
        combine(localDownloadsDao.getAllAnime(), snapshots) { animes, _ -> animes }.distinctUntilChanged()

    override fun observeEpisodes(animeId: Int) =
        combine(localEpisodeDao.getEpisodesForAnime(animeId), snapshots, operations) { rows, snapshot, active ->
            val byId = snapshot?.downloads.orEmpty().associateBy { it.request.id }
            val byUri = snapshot?.downloads.orEmpty().associateBy { it.request.uri.toString() }
            rows.mapNotNull { episode ->
                val key = episode.downloadId()
                val item = byId[key] ?: byUri[episode.episodeUrl]
                episode.toDownloadStatus(
                    indexedState = item?.let { DownloadState.getNameFromCount(it.state) },
                    indexedUrl = item?.request?.uri?.toString(),
                    progress = item?.percentDownloaded,
                    operation = active[key],
                    initialized = snapshot?.initialized == true,
                    waiting = snapshot?.waiting == true,
                )
            }
        }.distinctUntilChanged().flowOn(ioDispatcher)

    override fun downloadAnime(episode: EpisodeModel, media: AniListMedia) {
        if (episode.episodeUrl.isBlank()) return
        val row = LocalEpisode(episode.episodeUrl, media.idAniList, episode.getEpisodeNumberAsString(), DownloadState.STATE_QUEUED)
        runOperation(row, DownloadState.STATE_RESOLVING) {
            val matchingRows = localEpisodeDao.findEpisode(media.idAniList, row.episodeNumber)
            val snapshot = downloader.snapshot()
            if (matchingRows.any { findDownload(it, snapshot.downloads)?.state in activeDownloadStates }) return@runOperation
            val existing = matchingRows.firstOrNull { it.episodeUrl == row.episodeUrl } ?: matchingRows.firstOrNull()
            localDownloadsDao.insertIfMissing(LocalAnime(media.idAniList, media.title.userPreferred, media.coverImage.large))
            if (existing != null && existing.episodeUrl != row.episodeUrl) {
                val previousDownload = findDownload(existing)
                if (previousDownload != null) {
                    // Retry the existing request so Media3 retains its cache and stable identity.
                    downloader.enqueue(previousDownload.request)
                    return@runOperation
                }
                localEpisodeDao.delete(existing)
            }
            enqueue(row, media.title.userPreferred)
        }
    }

    override fun retry(episodeUrl: String) {
        scope.launch {
            val row = localEpisodeDao.find(episodeUrl) ?: return@launch
            runOperation(row, DownloadState.STATE_RESOLVING) {
                val item = findDownload(row)
                if (item != null && item.state != Download.STATE_FAILED) return@runOperation
                val title = localDownloadsDao.getAnimeById(row.animeId)?.title.orEmpty()
                if (item != null && item.request.uri.toString() == row.episodeUrl) {
                    downloader.enqueue(item.request)
                } else {
                    enqueue(row, title)
                }
            }
        }
    }

    override fun setPaused(episodeUrl: String, paused: Boolean) {
        scope.launch {
            val row = localEpisodeDao.find(episodeUrl) ?: return@launch
            val item = findDownload(row) ?: return@launch
            val allowed = if (paused) item.state in pausableStates else item.state == Download.STATE_STOPPED
            if (allowed) safely { downloader.setPaused(item.request.id, paused) }
        }
    }

    override fun remove(episodeUrl: String) {
        scope.launch {
            val row = localEpisodeDao.find(episodeUrl) ?: return@launch
            runOperation(row, DownloadState.STATE_REMOVING) {
                val item = findDownload(row)
                if (item != null) {
                    downloader.remove(item.request.id)
                    localEpisodeDao.updateEpisodeDownloadStatus(row.episodeUrl, DownloadState.STATE_REMOVING)
                    withTimeoutOrNull(30_000.milliseconds) {
                        downloader.snapshots.firstOrNull { snapshot ->
                            snapshot.downloads.none { it.request.id == item.request.id }
                        }
                    } ?: return@runOperation
                }
                localEpisodeDao.delete(row)
            }
        }
    }

    private suspend fun enqueue(row: LocalEpisode, title: String) {
        localEpisodeDao.upsert(row.copy(state = DownloadState.STATE_QUEUED))
        try {
            val source = playerRepository.getPlaybackSources(url = row.episodeUrl).firstOrNull()?.firstOrNull()
                ?: error("No stream available for download")
            downloader.enqueue(row.downloadId(), "$title - Episode ${row.episodeNumber}", source)
            withTimeoutOrNull(10_000.milliseconds) {
                downloader.snapshots.firstOrNull { snapshot -> snapshot.downloads.any { it.request.id == row.downloadId() } }
            } ?: error("Download service did not accept the episode")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            localEpisodeDao.updateEpisodeDownloadStatus(row.episodeUrl, DownloadState.STATE_FAILED)
            logError(e)
        }
    }

    private suspend fun findDownload(row: LocalEpisode): Download? {
        return findDownload(row, downloader.snapshot().downloads)
    }

    private fun findDownload(row: LocalEpisode, downloads: List<Download>): Download? {
        return downloads.firstOrNull { it.request.id == row.downloadId() }
            ?: downloads.firstOrNull { it.request.uri.toString() == row.episodeUrl }
    }

    private fun runOperation(row: LocalEpisode, state: DownloadState, action: suspend () -> Unit) {
        val id = row.downloadId()
        while (true) {
            val current = operations.value
            if (id in current) return
            if (operations.compareAndSet(current, current + (id to state))) break
        }
        scope.launch {
            try {
                safely { action() }
            } finally {
                operations.update { it - id }
            }
        }
    }

    private suspend fun safely(action: suspend () -> Unit) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError(e)
        }
    }

    private fun LocalEpisode.downloadId() = "animity:${animeId}:${episodeNumber}"

    private companion object {
        val pausableStates = setOf(Download.STATE_QUEUED, Download.STATE_DOWNLOADING, Download.STATE_RESTARTING)
        val activeDownloadStates = pausableStates + Download.STATE_STOPPED + Download.STATE_COMPLETED + Download.STATE_REMOVING
    }
}
