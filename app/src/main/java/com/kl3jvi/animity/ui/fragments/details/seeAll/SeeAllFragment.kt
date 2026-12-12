package com.kl3jvi.animity.ui.fragments.details.seeAll

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.GridLayoutManager
import com.kl3jvi.animity.R
import com.kl3jvi.animity.cardAnime
import com.kl3jvi.animity.databinding.FragmentSeeAllBinding
import com.kl3jvi.animity.ui.fragments.home.HomeViewModel
import com.kl3jvi.animity.utils.UiResult
import com.kl3jvi.animity.utils.calculateNoOfColumns
import com.kl3jvi.animity.utils.collect
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SeeAllFragment : Fragment(R.layout.fragment_see_all) {
    private var binding: FragmentSeeAllBinding? = null
    private val viewModel: HomeViewModel by activityViewModels()
    private val args by navArgs<SeeAllFragmentArgs>()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentSeeAllBinding.bind(view)
        initViews()
    }

    private fun initViews() {
        collect(viewModel.homeDataUiState) {
            when (it) {
                is UiResult.Error -> {
                    binding?.seeAllRecyclerView?.isVisible = false
                    binding?.progressBar?.isVisible = false
                    binding?.errorTextView?.isVisible = true
                }

                UiResult.Loading -> {
                    binding?.seeAllRecyclerView?.isVisible = false
                    binding?.progressBar?.isVisible = true
                    binding?.errorTextView?.isVisible = false
                }

                is UiResult.Success -> {
                    // args.type is the row's title as Home showed it. Genre rows arrive in a
                    // second emission, so keep loading until the row turns up.
                    val data = it.data.rows.firstOrNull { row -> row.title(resources) == args.type }?.items
                    binding?.seeAllRecyclerView?.isVisible = data != null
                    binding?.progressBar?.isVisible = data == null
                    binding?.errorTextView?.isVisible = false
                    if (data == null) return@collect
                    binding?.seeAllRecyclerView
                        ?.apply {
                            val widthOfView = 120f
                            val numberOfColumns = calculateNoOfColumns(widthOfView)
                            layoutManager = GridLayoutManager(requireContext(), numberOfColumns)
                        }?.withModels {
                            data.forEach {
                                cardAnime {
                                    id(it.idAniList)
                                    animeInfo(it)
                                    isVisible(true)
                                    clickListener { view ->
                                        SeeAllFragmentDirections
                                            .seeAllToDetails(it, 0)
                                            .also {
                                                view.findNavController().navigate(it)
                                            }
                                    }
                                }
                            }
                        }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }
}
