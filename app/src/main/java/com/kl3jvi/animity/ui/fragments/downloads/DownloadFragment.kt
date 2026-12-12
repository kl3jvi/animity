package com.kl3jvi.animity.ui.fragments.downloads

import android.os.Bundle
import android.view.View
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.kl3jvi.animity.R
import com.kl3jvi.animity.databinding.FragmentDownloadBinding
import com.kl3jvi.animity.downloads
import com.kl3jvi.animity.ui.fragments.base.AnimityFragment
import com.kl3jvi.animity.utils.Constants.Companion.showSnack
import com.kl3jvi.animity.utils.UiResult
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.epoxy.withModels
import com.kl3jvi.animity.utils.navigateSafe
import com.kl3jvi.animity.utils.padTopForStatusBar
import com.kl3jvi.animity.utils.show
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class DownloadFragment : AnimityFragment(R.layout.fragment_download) {
    private var binding: FragmentDownloadBinding? = null
    private val viewModel: DownloadViewModel by viewModels()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentDownloadBinding.bind(view)
        setupViews()
    }

    private fun setupViews() {
        binding?.downloadsTitle?.padTopForStatusBar()
        binding?.downloadsList?.layoutManager = LinearLayoutManager(requireContext())
        viewLifecycleOwner.collect(viewModel.listOfAnimes) {
            when (it) {
                is UiResult.Success -> {
                    binding?.emptyState?.show(
                        it.data.isEmpty(),
                        icon = R.drawable.ic_download_outline,
                        title = R.string.downloads_empty,
                        message = R.string.downloads_empty_message,
                    )
                    binding?.downloadsList
                        ?.withModels(listener) {
                            it.data.forEach { anime ->
                                downloads {
                                    id(anime.id)
                                    anime(anime)
                                    clickListener { view ->
                                        view.navigateSafe(
                                            DownloadFragmentDirections.actionNavigationDownloadsToDownloadedEpisodesFragment(
                                                anime.id,
                                                anime.title,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                }

                is UiResult.Error -> {
                    binding?.emptyState?.show(
                        true,
                        icon = R.drawable.ic_download_outline,
                        title = R.string.downloads_load_error,
                    )
                }
                UiResult.Loading -> {}
            }
        }
    }

    override fun showLoading(show: Boolean) = Unit

    override fun handleError(e: Throwable) {
        showSnack(binding?.root, e.message ?: "An error occurred")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }
}
