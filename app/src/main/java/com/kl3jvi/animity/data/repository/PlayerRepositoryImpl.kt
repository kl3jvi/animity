@file:OptIn(ExperimentalCoroutinesApi::class)

package com.kl3jvi.animity.data.repository

import com.kl3jvi.animity.data.model.ui_models.EpisodeEntity
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.PlaybackSource
import com.kl3jvi.animity.domain.model.EpisodeLookup
import com.kl3jvi.animity.domain.repositories.PlayerRepository
import com.kl3jvi.animity.extensions.ExtensionMedia
import com.kl3jvi.animity.extensions.ExtensionSources
import com.kl3jvi.animity.persistence.EpisodeDao
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

class PlayerRepositoryImpl
@Inject
constructor(
    private val episodeDao: EpisodeDao,
    private val ioDispatcher: CoroutineDispatcher,
    private val extensions: ExtensionSources,
) : PlayerRepository {
    override fun getPlaybackSources(
        header: Map<String, String>,
        url: String,
        lookup: EpisodeLookup?,
    ): Flow<List<PlaybackSource>> = flow {
        val providers = providers()
        // The episode came from an extension that has since been removed: nothing can play it.
        val primary = providers.firstOrNull { it.owns(url) } ?: return@flow emit(emptyList())
        val sources = trySources { resolve(primary, header, url) }
        emit(sources)
        val criteria = lookup ?: return@flow
        val number = episodeNumber(criteria.episodeNumber) ?: return@flow
        val providerOrder = listOf(primary) + providers.filter { it != primary }
        val byProvider = mutableMapOf(primary to sources)
        val alternatives = providerOrder.drop(1).map { provider ->
            flow {
                emit(provider to trySources {
                    val episodeUrl = findEpisodeUrl(provider, criteria, number) ?: return@trySources emptyList()
                    resolve(provider, header, episodeUrl)
                })
            }
        }
        merge(*alternatives.toTypedArray()).collect { (provider, available) ->
            if (available.isNotEmpty()) {
                byProvider[provider] = available
                // Two extensions can reach the same stream; show it once.
                emit(providerOrder.flatMap { byProvider[it].orEmpty() }.distinctBy { it.url })
            }
        }
    }.flowOn(ioDispatcher)

    private suspend fun resolve(provider: Provider, headers: Map<String, String>, url: String): List<PlaybackSource> =
        provider.streams(headers, url).map { it.copy(provider = it.provider ?: provider.label) }

    private suspend fun findEpisodeUrl(provider: Provider, lookup: EpisodeLookup, number: java.math.BigDecimal): String? =
        provider.episodes(lookup).filter { episodeNumber(it.episodeNumber) == number }
            .map { it.episodeUrl }.filter(String::isNotBlank).distinct().singleOrNull()

    private suspend fun trySources(resolve: suspend () -> List<PlaybackSource>): List<PlaybackSource> =
        try {
            resolve()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            emptyList()
        }

    override suspend fun upsertEpisode(episodeEntity: EpisodeEntity) {
        withContext(ioDispatcher) {
            if (episodeDao.isEpisodeOnDatabase(episodeEntity.episodeUrl) && episodeEntity.watchedDuration > 0) {
                episodeDao.updateEpisode(episodeEntity)
            } else {
                episodeDao.insertEpisode(episodeEntity)
            }
        }
    }

    override suspend fun savedProgress(episodeUrl: String): EpisodeEntity? =
        withContext(ioDispatcher) { episodeDao.findEpisode(episodeUrl) }

    /** An installed extension, as a source of episodes and streams. */
    private class Provider(
        val label: String,
        val owns: (episodeUrl: String) -> Boolean,
        val episodes: suspend (EpisodeLookup) -> List<EpisodeModel>,
        val streams: suspend (headers: Map<String, String>, episodeUrl: String) -> List<PlaybackSource>,
    )

    private fun providers(): List<Provider> =
        extensions.installed.map { extension ->
            Provider(
                label = extension.name,
                owns = { ExtensionSources.decode(it)?.first == extension.id },
                episodes = { extensions.episodes(extension, ExtensionMedia(it.animeId, it.titles, it.year)) },
                streams = { _, url -> extensions.sources(url) },
            )
        }
}

private val episodePrefix = Regex("^episode\\s+", RegexOption.IGNORE_CASE)

internal fun episodeNumber(label: String) =
    label.trim().replace(episodePrefix, "").toBigDecimalOrNull()?.stripTrailingZeros()
