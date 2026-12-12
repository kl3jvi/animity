package com.kl3jvi.animity.domain.model

/** One anime on the viewer's Watching or Rewatching list, with how far they are. */
data class ContinueWatching(
    val media: AniListMedia,
    val progress: Int,
) {
    val nextEpisode: Int get() = progress + 1

    /** 0–100: share of episodes watched, or 0 when AniList does not know the episode count. */
    val percentWatched: Int
        get() = media.episodes?.takeIf { it > 0 }?.let { progress * 100 / it } ?: 0
}
