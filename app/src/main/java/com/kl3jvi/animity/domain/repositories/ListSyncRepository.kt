package com.kl3jvi.animity.domain.repositories

import com.kl3jvi.animity.domain.model.ContinueWatching
import com.kl3jvi.animity.domain.model.ListEntry

/**
 * The viewer's AniList anime list. Calls throw Apollo exceptions on network and GraphQL errors.
 */
interface ListSyncRepository {
    /** Saves [entry] for [mediaId] and returns what AniList stored. */
    suspend fun save(
        mediaId: Int,
        entry: ListEntry,
    ): ListEntry

    suspend fun remove(entryId: Int)

    /**
     * Records that the viewer finished [episode] of [mediaId], following [afterWatching].
     * Returns the entry AniList now holds, or null when nothing needed to change.
     */
    suspend fun recordWatched(
        mediaId: Int,
        episode: Int,
    ): ListEntry?

    /** Watching and Rewatching anime, most recently updated first; empty when signed out. */
    suspend fun continueWatching(): List<ContinueWatching>
}
