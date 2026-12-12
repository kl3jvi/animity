@file:OptIn(ExperimentalCoroutinesApi::class)

package com.kl3jvi.animity.ui.fragments.details.animeDetails

import android.os.Bundle
import android.view.View
import android.view.animation.AnimationUtils
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.downloader.DownloadState
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.databinding.FragmentEpisodeContainerBinding
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.episodeLarge
import com.kl3jvi.animity.ui.activities.player.playEpisode
import com.kl3jvi.animity.ui.fragments.downloads.label
import com.kl3jvi.animity.utils.collect
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@AndroidEntryPoint
class EpisodeContainer : Fragment(R.layout.fragment_episode_container) {
    private lateinit var binding: FragmentEpisodeContainerBinding
    private val viewModel: DetailsViewModel by activityViewModels()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentEpisodeContainerBinding.bind(view)
        val args = requireArguments()
        val episodes = args.getParcelableArrayList<EpisodeModel>(ARG_EPISODE_LIST)!!
        val animeData = args.getParcelable<AniListMedia>(ANIME_DATA)
        val desiredPosition = args.getInt(DESIRED_POSITION)
        val increase = args.getInt(INCREASER)
        val step = if (increase == 0) 0 else increase * 50
        // desiredPosition is an episode number; find it in this chunk (-1 when it is elsewhere).
        val targetIndex = episodes.indexOfFirst { it.getEpisodeNumberOnly() == desiredPosition }
        var firstBind = true
        fun bind(states: Map<String, DownloadState>) {
            bindEpisodeList(episodes, animeData, targetIndex, step, states, {
                if (firstBind && targetIndex >= 0) {
                    binding.episodeListRecycler.scrollToPosition(targetIndex)
                }
                firstBind = false
            }) {
                val animation = AnimationUtils.loadAnimation(requireContext(), R.anim.blink_animation)
                it.startAnimation(animation)
            }
        }

        if (animeData == null) {
            bind(emptyMap())
        } else {
            val downloads = viewModel.observeDownloads(animeData.idAniList)
                .map { rows -> rows.associate { it.episodeNumber to it.state } }
                .distinctUntilChanged()
            viewLifecycleOwner.collect(downloads) { bind(it) }
        }

        viewLifecycleOwner.collect(viewModel.unlockPrompt) {
            val fragments = requireActivity().supportFragmentManager
            if (fragments.findFragmentByTag(UnlockDownloadsSheet.TAG) == null) {
                UnlockDownloadsSheet().show(fragments, UnlockDownloadsSheet.TAG)
            }
        }
    }

    private fun bindEpisodeList(
        episodes: List<EpisodeModel>,
        animeDetails: AniListMedia?,
        targetIndex: Int,
        increaser: Int,
        downloadStates: Map<String, DownloadState>,
        listBuildCallBack: () -> Unit,
        runBlinkAnimation: (View) -> Unit,
    ) {
        binding.episodeListRecycler.withModels {
            episodes.forEachIndexed { index, episodeModel ->
                episodeLarge {
                    id(episodeModel.episodeUrl.ifBlank { episodeModel.officialUrl.orEmpty() })
                    vm(viewModel)
                    animeDetails(animeDetails)
                    clickListener { view ->
                        view.playEpisode(episodeModel, animeDetails)
                    }
                    showTitle(episodeModel.episodeName.isNotEmpty())
                    isFiller(episodeModel.isFiller)
                    val state = downloadStates[episodeModel.getEpisodeNumberAsString()]
                        ?: DownloadState.STATE_NOT_DOWNLOADED
                    downloadStatus(if (state == DownloadState.STATE_NOT_DOWNLOADED) null else getString(state.label))
                    showButton(animeDetails != null && episodeModel.episodeUrl.isNotBlank() &&
                        state in setOf(DownloadState.STATE_NOT_DOWNLOADED, DownloadState.STATE_FAILED))

                    imageUrl(
                        when {
                            episodeModel.thumb.isNotEmpty() -> episodeModel.thumb
                            animeDetails?.streamingEpisode?.getOrNull(index + increaser)?.thumbnail == null -> {
                                animeDetails?.bannerImage?.ifEmpty { animeDetails.coverImage.large }
                            }

                            animeDetails.streamingEpisode.getOrNull(index + increaser)?.thumbnail != null -> {
                                animeDetails.streamingEpisode.getOrNull(index + increaser)?.thumbnail
                            }

                            else -> animeDetails.coverImage.large
                        },
                    )
                    episodeInfo(episodeModel)
                    onBind { _, view, _ ->
                        if (index == targetIndex) {
                            // Apply a translation animation to the root view of the data binding layout
                            runBlinkAnimation(view.dataBinding.root)
                        }
                    }
                }
            }
            listBuildCallBack()
        }
    }

    companion object {
        private const val ARG_EPISODE_LIST = "episode_list"
        private const val ANIME_DATA = "anime_data"
        private const val DESIRED_POSITION = "desired_position"
        private const val INCREASER = "increaser"

        fun newInstance(
            episodeList: List<EpisodeModel>,
            increaser: Int,
            animeDetails: AniListMedia,
            desiredPosition: Int,
        ): EpisodeContainer {
            return EpisodeContainer().apply {
                arguments =
                    Bundle().apply {
                        putParcelableArrayList(ARG_EPISODE_LIST, ArrayList(episodeList))
                        putParcelable(ANIME_DATA, animeDetails)
                        putInt(INCREASER, increaser)
                        putInt(DESIRED_POSITION, desiredPosition)
                    }
            }
        }
    }
}

fun <K, V> Map<K, V>.toPair(): List<Pair<K, V>> {
    return mapNotNull { it.key to it.value }
}
