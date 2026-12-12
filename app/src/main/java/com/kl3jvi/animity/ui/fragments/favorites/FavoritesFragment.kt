package com.kl3jvi.animity.ui.fragments.favorites

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.paging.LoadState
import androidx.recyclerview.widget.GridLayoutManager
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.databinding.FragmentFavoritesBinding
import com.kl3jvi.animity.utils.BottomNavScrollListener
import com.kl3jvi.animity.utils.Constants.Companion.showSnack
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.padTopForStatusBar
import com.kl3jvi.animity.utils.show
import com.kl3jvi.animity.utils.epoxy.FavoritesSearchController
import com.kl3jvi.animity.utils.epoxy.setupBottomNavScrollListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job

@Suppress("SameParameterValue")
@ExperimentalCoroutinesApi
@AndroidEntryPoint
class FavoritesFragment : Fragment(R.layout.fragment_favorites) {
    private val viewModel: FavoritesViewModel by viewModels()
    private var binding: FragmentFavoritesBinding? = null
    private lateinit var pagingController: FavoritesSearchController
    private val listener: BottomNavScrollListener by lazy {
        requireActivity() as BottomNavScrollListener
    }
    private var job: Job? = null

    @Inject
    lateinit var analytics: Analytics

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentFavoritesBinding.bind(view)
        pagingController = FavoritesSearchController(analytics)
        observeAniList()
        initViews()
    }

    private fun initViews() {
        binding?.favoritesTitle?.padTopForStatusBar()
        binding?.swipeLayout?.setOnRefreshListener {
            observeAniList()
            viewModel.refreshFavorites()
        }
        binding?.favoritesRecycler
            ?.setupBottomNavScrollListener(listener)
            ?.apply {
                setController(pagingController)
                layoutManager = GridLayoutManager(requireContext(), GRID_COLUMNS)
            }
        pagingController.addLoadStateListener { states ->
            val empty = states.refresh is LoadState.NotLoading && pagingController.adapter.itemCount == 0
            showEmpty(empty, error = false)
        }
    }

    private fun showEmpty(
        show: Boolean,
        error: Boolean,
    ) = binding?.emptyState?.show(
        show,
        icon = R.drawable.ic_favorite_outline,
        title = if (error) R.string.error_getting_favorites else R.string.favorites_empty_title,
        message = if (error) null else R.string.favorites_empty_message,
    )

    private fun observeAniList() {
        job?.cancel()
        job =
            collect(viewModel.favoritesList) { favoritesUiState ->
                when (favoritesUiState) {
                    is FavouriteState.Error -> {
                        showEmpty(true, error = true)
                        binding?.swipeLayout?.isRefreshing = false
                    }

                    FavouriteState.Loading -> {
                        binding?.swipeLayout?.isRefreshing = true
                    }

                    is FavouriteState.Success -> {
                        binding?.swipeLayout?.isRefreshing = false
                        binding?.favoritesRecycler?.apply {
                            pagingController.submitData(favoritesUiState.data)
                        }
                    }
                }
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    fun showLoading(show: Boolean) = Unit

    fun handleError(e: Throwable) = showSnack(binding?.root, e.message)

    private companion object {
        const val GRID_COLUMNS = 3
    }
}
