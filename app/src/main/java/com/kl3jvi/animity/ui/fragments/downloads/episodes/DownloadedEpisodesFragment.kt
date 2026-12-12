package com.kl3jvi.animity.ui.fragments.downloads.episodes

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.navArgs
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.downloader.DownloadState
import com.kl3jvi.animity.databinding.FragmentDownloadedEpisodesBinding
import com.kl3jvi.animity.domain.model.EpisodeDownload
import com.kl3jvi.animity.episodeList
import com.kl3jvi.animity.ui.activities.player.PlayerActivity
import com.kl3jvi.animity.ui.fragments.downloads.label
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.launchActivity
import com.kl3jvi.animity.utils.show
import dagger.hilt.android.AndroidEntryPoint
import io.animity.anime_player.playback.AnimityPlayerData
import io.animity.anime_player.playback.PlaybackType
import io.animity.anime_player.player.AnimityPlayer.Companion.ANIME_DATA
import kotlinx.coroutines.ExperimentalCoroutinesApi

@AndroidEntryPoint
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadedEpisodesFragment : Fragment(R.layout.fragment_downloaded_episodes) {
    private val viewModel: DownloadedEpisodesViewModel by viewModels()
    private val args: DownloadedEpisodesFragmentArgs by navArgs()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentDownloadedEpisodesBinding.bind(view)
        viewLifecycleOwner.collect(viewModel.downloadedEpisodes) { downloads ->
            binding.emptyState.show(
                downloads.isEmpty(),
                icon = R.drawable.ic_download_outline,
                title = R.string.downloads_empty,
            )
            binding.epoxyRecyclerView.withModels {
                downloads.sortedWith(compareBy<EpisodeDownload> { it.episodeNumber.toDoubleOrNull() ?: Double.MAX_VALUE }
                    .thenBy { it.episodeNumber }).forEach { episode ->
                    episodeList {
                        id(episode.episodeUrl)
                        title(getString(R.string.download_episode_title, episode.episodeNumber))
                        val label = getString(episode.state.label)
                        status(episode.percent?.takeIf { episode.state != DownloadState.STATE_COMPLETED }
                            ?.let { getString(R.string.download_status_percent, label, it) } ?: label)
                        progress(episode.percent ?: -1)
                        showProgress(episode.state == DownloadState.STATE_DOWNLOADING)
                        playable(episode.cachedUrl != null)
                        showActions(episode.state !in busyStates)
                        clickListener { _: View -> episode.cachedUrl?.let { url -> play(episode, url) } }
                        actionsListener { anchor -> showActions(anchor, episode) }
                    }
                }
            }
        }
    }

    private fun play(episode: EpisodeDownload, url: String) {
        requireContext().launchActivity<PlayerActivity> {
            putExtra(
                ANIME_DATA,
                AnimityPlayerData(
                    animeId = args.animePassId.toString(),
                    playbackType = PlaybackType.Local(url),
                    episodeTitle = args.title,
                    episodeNumber = episode.episodeNumber,
                    episodeThumb = "",
                ),
            )
        }
    }

    private fun showActions(anchor: View, episode: EpisodeDownload) {
        val url = episode.episodeUrl
        PopupMenu(anchor.context, anchor).apply {
            when (episode.state) {
                DownloadState.STATE_QUEUED, DownloadState.STATE_WAITING,
                DownloadState.STATE_DOWNLOADING, DownloadState.STATE_RESTARTING ->
                    menu.add(R.string.download_pause).setOnMenuItemClickListener { viewModel.setPaused(url, true); true }
                DownloadState.STATE_STOPPED ->
                    menu.add(R.string.download_resume).setOnMenuItemClickListener { viewModel.setPaused(url, false); true }
                DownloadState.STATE_FAILED ->
                    menu.add(R.string.download_retry).setOnMenuItemClickListener { viewModel.retry(url); true }
                else -> Unit
            }
            menu.add(R.string.download_remove).setOnMenuItemClickListener {
                AlertDialog.Builder(anchor.context)
                    .setMessage(R.string.download_remove_confirmation)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.download_remove) { _, _ -> viewModel.remove(url) }
                    .show()
                true
            }
            show()
        }
    }

    private companion object {
        val busyStates = setOf(DownloadState.STATE_RESOLVING, DownloadState.STATE_REMOVING)
    }
}
