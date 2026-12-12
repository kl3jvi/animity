package com.kl3jvi.animity.data.repository

import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.data.mapper.toAniListMedia
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.Episodes
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.extensions.ExtensionMedia
import com.kl3jvi.animity.extensions.ExtensionSources
import com.kl3jvi.animity.domain.repositories.DetailsRepository
import com.kl3jvi.animity.persistence.EpisodeDao
import com.kl3jvi.animity.utils.logError
import com.kl3jvi.animity.utils.or1
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class DetailsRepositoryImpl
@Inject
constructor(
    private val extensions: ExtensionSources,
    private val ioDispatcher: CoroutineDispatcher,
    private val episodeDao: EpisodeDao,
    private val aniListGraphQlClient: AniListGraphQlClient,
) : DetailsRepository {
    override fun fetchEpisodeList(media: AniListMedia): Flow<Sequence<EpisodeModel>> {
        val malId = media.idMal.or1()
        return combine(
            flow { emit(getListOfEpisodes(media)) },
            getEpisodesPercentage(media.idAniList),
            getEpisodeTitlesFromKitsu(malId),
        ) { episodeModels, episodeEntities, kitsuEpisodes ->
            val episodeEntitiesMap = episodeEntities.associateBy { it.episodeUrl }
            val officialNames = media.streamingEpisode.namesByEpisodeLabel()
            episodeModels.asSequence().map { episode ->
                episode.apply {
                    percentage = episodeEntitiesMap[episodeUrl]?.getWatchedPercentage() ?: 0
                    kitsuEpisodes[episodeNumber]?.let { kitsuEpisode ->
                        episodeName = kitsuEpisode.episodeName
                        thumb = kitsuEpisode.thumb
                    } ?: officialNames[episodeNumber]?.let { episodeName = it }
                        ?: officialNames["Episode $episodeNumber"]?.let { episodeName = it }
                }
            }
        }.flowOn(ioDispatcher)
    }

    private fun List<Episodes>?.namesByEpisodeLabel(): Map<String, String> {
        if (isNullOrEmpty()) return emptyMap()
        val names = HashMap<String, String>(size)
        for (item in this) {
            val title = item.title ?: continue
            val label = title.substringBefore(" -").trim()
            if (label.isEmpty()) continue
            names[label] = title.substringAfter("-", title).trim()
        }
        return names
    }

    override fun fullMedia(id: Int): Flow<AniListMedia?> =
        flow {
            emit(aniListGraphQlClient.getMedia(id).data?.Media.toAniListMedia())
        }.catch { error ->
            logError(error)
            emit(null)
        }.flowOn(ioDispatcher)

    /** The first installed extension that lists episodes for [media]; none installed, none listed. */
    private suspend fun getListOfEpisodes(media: AniListMedia): List<EpisodeModel> {
        val title = media.title
        val lookup = ExtensionMedia(
            anilistId = media.idAniList,
            titles = listOf(title.romaji, title.english, title.userPreferred, title.native).filter(String::isNotBlank).distinct(),
            year = media.startDate?.year ?: media.seasonYear,
        )
        for (extension in extensions.installed) {
            val episodes = tryEpisodes { extensions.episodes(extension, lookup) }
            if (episodes.isNotEmpty()) return episodes
        }
        return emptyList()
    }

    private suspend fun tryEpisodes(load: suspend () -> List<EpisodeModel>): List<EpisodeModel> =
        try {
            load()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError(e)
            emptyList()
        }

    private fun getEpisodesPercentage(aniListId: Int) =
        episodeDao.getEpisodesByAnime(aniListId).catch { emit(emptyList()) }

    private fun getEpisodeTitlesFromKitsu(id: Int) =
        flow {
            emit(aniListGraphQlClient.getEpisodesFromKitsu(id))
        }.catch { emit(emptyMap()) }
}
