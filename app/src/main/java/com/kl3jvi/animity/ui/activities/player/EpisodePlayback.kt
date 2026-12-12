package com.kl3jvi.animity.ui.activities.player

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.Toast
import com.google.android.material.snackbar.Snackbar
import com.kl3jvi.animity.R
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.domain.model.EpisodeLookup
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.utils.launchActivity
import io.animity.anime_player.playback.AnimityPlayerData
import io.animity.anime_player.playback.PlaybackType
import io.animity.anime_player.player.AnimityPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val OFFICIAL_EPISODE_URL = "official_episode_url"
internal const val EPISODE_LOOKUP = "provider_episode_lookup"

@OptIn(ExperimentalCoroutinesApi::class)
internal fun View.playEpisode(episode: EpisodeModel, media: AniListMedia?) {
    if (episode.episodeUrl.isBlank()) {
        showPlaybackMessage(context.getString(R.string.stream_unavailable), episode.officialUrl)
        return
    }
    context.launchActivity<PlayerActivity> {
        putExtra(OFFICIAL_EPISODE_URL, episode.officialUrl)
        if (media != null) {
            putExtra(
                EPISODE_LOOKUP,
                EpisodeLookup(
                    media.idAniList,
                    listOf(media.title.romaji, media.title.english, media.title.userPreferred, media.title.native)
                        .filterNotNull().distinct(),
                    media.startDate?.year ?: media.seasonYear,
                    episode.episodeNumber,
                ),
            )
        }
        putExtra(
            AnimityPlayer.ANIME_DATA,
            AnimityPlayerData(
                animeId = media?.idAniList.toString(),
                playbackType = PlaybackType.Internet(episode.episodeUrl),
                episodeTitle = media?.title?.userPreferred.orEmpty(),
                episodeNumber = episode.episodeNumber,
                episodeThumb = episode.thumb,
            ),
        )
    }
}

internal fun View.showPlaybackMessage(message: String, officialUrl: String?) {
    val snackbar = Snackbar.make(this, message, Snackbar.LENGTH_LONG)
    val link = officialUrl?.toHttpUrlOrNull()
    if (link != null) {
        snackbar.setAction(R.string.open_provider) { context.openOfficialEpisode(link.toString()) }
    }
    snackbar.show()
}

private fun Context.openOfficialEpisode(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, R.string.provider_link_unavailable, Toast.LENGTH_LONG).show()
    }
}
