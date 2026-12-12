package com.kl3jvi.animity.data.repository

import com.kl3jvi.animity.data.mapper.convert
import com.kl3jvi.animity.data.mapper.toAniListMedia
import com.kl3jvi.animity.data.mapper.toDomain
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.domain.model.ContinueWatching
import com.kl3jvi.animity.domain.model.FuzzyDate
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.domain.model.afterWatching
import com.kl3jvi.animity.domain.repositories.ListSyncRepository
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class ListSyncRepositoryImpl
@Inject
constructor(
    private val aniList: AniListGraphQlClient,
    private val localStorage: PersistenceRepository,
    private val ioDispatcher: CoroutineDispatcher,
) : ListSyncRepository {
    override suspend fun save(
        mediaId: Int,
        entry: ListEntry,
    ): ListEntry =
        withContext(ioDispatcher) {
            aniList.saveListEntry(mediaId, entry).dataAssertNoErrors
                .SaveMediaListEntry?.listEntry?.toDomain() ?: entry
        }

    override suspend fun remove(entryId: Int) {
        withContext(ioDispatcher) { aniList.deleteListEntry(entryId).dataAssertNoErrors }
    }

    override suspend fun recordWatched(
        mediaId: Int,
        episode: Int,
    ): ListEntry? =
        withContext(ioDispatcher) {
            // Read the entry fresh: it may have changed on another device since the page loaded.
            val media = aniList.getMedia(mediaId).dataAssertNoErrors.Media.toAniListMedia()
            val updated = media?.listEntry.afterWatching(episode, media?.episodes, FuzzyDate.today())
            updated?.let { save(mediaId, it) }
        }

    override suspend fun continueWatching(): List<ContinueWatching> =
        withContext(ioDispatcher) {
            val userId = localStorage.aniListUserId?.toIntOrNull() ?: return@withContext emptyList()
            aniList.getContinueWatching(userId).dataAssertNoErrors.Page?.mediaList.orEmpty()
                .mapNotNull { item ->
                    val media = item?.media?.homeMedia ?: return@mapNotNull null
                    ContinueWatching(media.convert(), item.progress ?: 0)
                }
        }
}
