package com.kl3jvi.animity.ui.fragments.schedule

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.findNavController
import com.kl3jvi.animity.R
import com.kl3jvi.animity.airingAnime
import com.kl3jvi.animity.currentTime
import com.kl3jvi.animity.domain.model.AiringInfo
import com.kl3jvi.animity.databinding.FragmentAiringBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DayAnimeFragment : Fragment(R.layout.fragment_airing) {
    private var binding: FragmentAiringBinding? = null

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentAiringBinding.bind(view)
        val args = requireArguments()
        val data = args.getParcelableArrayList<AiringInfo>(ARG_ANIME_LIST)!!

        loadData(data)
    }

    private fun loadData(data: List<AiringInfo>) {
        val sortedData = data.sortedBy { it.airsAt }

        val currentTime = System.currentTimeMillis()
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val formattedTime = timeFormat.format(Date(currentTime))
        val upcomingAnimeIndex = sortedData.indexOfFirst { (it.airsAt ?: 0) > (currentTime / 1000) }

        val airedAnime: List<AiringInfo>
        val upcomingAnime: List<AiringInfo>

        if (upcomingAnimeIndex != -1) {
            airedAnime = sortedData.take(upcomingAnimeIndex)
            upcomingAnime = sortedData.drop(upcomingAnimeIndex)
        } else {
            airedAnime = sortedData
            upcomingAnime = emptyList()
        }

        binding?.epoxyRecyclerView?.withModels {
            airedAnime.forEach { airingInfo ->
                airingAnime {
                    id(airingInfo.media?.idAniList)
                    animeInfo(airingInfo)
                    clickListener { view ->
                        airingInfo.media?.let {
                            val directions =
                                ScheduleFragmentDirections.scheduleToDetails(
                                    it,
                                    airingInfo.episode ?: 0,
                                )
                            view.findNavController().navigate(directions)
                        }
                    }
                }
            }

            currentTime {
                id("current_time")
                time("Current time $formattedTime") // Replace with formatted current time
            }

            upcomingAnime.forEach { airingInfo ->
                airingAnime {
                    id(airingInfo.media?.idAniList)
                    animeInfo(airingInfo)
                    clickListener { view ->
                        airingInfo.media?.let {
                            val directions =
                                ScheduleFragmentDirections.scheduleToDetails(
                                    it,
                                    airingInfo.episode ?: 0,
                                )
                            view.findNavController().navigate(directions)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        binding = null
    }

    companion object {
        private const val ARG_ANIME_LIST = "arg_anime_list"

        fun newInstance(airingInfo: List<AiringInfo>): DayAnimeFragment {
            return DayAnimeFragment().apply {
                arguments =
                    Bundle().apply {
                        putParcelableArrayList(ARG_ANIME_LIST, ArrayList(airingInfo))
                    }
            }
        }
    }
}
