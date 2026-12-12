package com.kl3jvi.animity.ui.fragments.search

import android.os.Bundle
import android.view.View
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.paging.LoadState
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.data.enums.SortType
import com.kl3jvi.animity.databinding.FragmentSearchBinding
import com.kl3jvi.animity.gridHeader
import com.kl3jvi.animity.searchLayout
import com.kl3jvi.animity.utils.BottomNavScrollListener
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.collectLatest
import com.kl3jvi.animity.utils.dismissKeyboard
import com.kl3jvi.animity.utils.epoxy.PagingSearchController
import com.kl3jvi.animity.utils.epoxy.setupBottomNavScrollListener
import com.kl3jvi.animity.utils.navigateSafe
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SearchFragment : Fragment(R.layout.fragment_search) {
    private val viewModel: SearchViewModel by activityViewModels()
    private var binding: FragmentSearchBinding? = null
    private lateinit var listener: BottomNavScrollListener

    private val animeController: PagingSearchController by lazy {
        PagingSearchController(
            analytics,
            viewModel.myId.toInt(),
            getString(R.string.top_results),
        )
    }

    @Inject
    lateinit var analytics: Analytics

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentSearchBinding.bind(view)
        listener = requireActivity() as BottomNavScrollListener

        applyStatusBarInset()
        initSearchField()
        initSortChips()
        initResults()
        initBrowse()
        showMode(binding?.mainSearch?.query?.toString().orEmpty())
    }

    // The activity toolbar is hidden here, so the title clears the status bar itself.
    private fun applyStatusBarInset() {
        val title = binding?.searchTitle ?: return
        val baseTop = title.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(title) { v, insets ->
            v.updatePadding(top = baseTop + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
            insets
        }
    }

    private fun initSearchField() {
        binding?.mainSearch?.setOnQueryTextListener(
            object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String): Boolean {
                    dismissKeyboard(binding?.mainSearch)
                    return true
                }

                override fun onQueryTextChange(query: String): Boolean {
                    viewModel.onSearchQueryChanged(query)
                    showMode(query)
                    return true
                }
            },
        )
    }

    private fun initSortChips() {
        val binding = binding ?: return
        mapOf(
            binding.sortPopularity to SortType.POPULARITY,
            binding.sortTrending to SortType.TRENDING,
            binding.sortScore to SortType.AVERAGE_SCORE,
            binding.sortReleaseDate to SortType.START_DATE,
            binding.sortFavourites to SortType.FAVOURITES,
            binding.sortEpisodes to SortType.EPISODES,
            binding.sortTitle to SortType.TITLE,
        ).forEach { (chip, sortType) ->
            chip.isChecked = viewModel.isSortEnabled(sortType)
            chip.setOnCheckedChangeListener { _, checked -> viewModel.setSortEnabled(sortType, checked) }
        }
    }

    private fun initResults() {
        binding?.searchRecycler?.apply {
            layoutManager = GridLayoutManager(context, GRID_COLUMNS)
            setupBottomNavScrollListener(listener)
            hideKeyboardOnDrag()
            setController(animeController)
        }
        animeController.addLoadStateListener { states ->
            val query = viewModel.lastSearchQuery
            val nothingFound =
                states.refresh is LoadState.NotLoading && animeController.adapter.itemCount == 0
            binding?.noResults?.apply {
                isVisible = nothingFound && query.length >= MIN_QUERY_LENGTH
                text = getString(R.string.no_results_for, query)
            }
        }
        collectLatest(viewModel.searchList) { animeController.submitData(it) }
    }

    private fun initBrowse() {
        binding?.browseRecycler?.apply {
            layoutManager = GridLayoutManager(context, GRID_COLUMNS)
            setupBottomNavScrollListener(listener)
            hideKeyboardOnDrag()
        }
        viewLifecycleOwner.collect(viewModel.browseList) { items ->
            binding?.browseRecycler?.withModels {
                if (items.isEmpty()) return@withModels
                gridHeader {
                    id("popular_right_now")
                    title(getString(R.string.popular_right_now))
                    spanSizeOverride { totalSpanCount, _, _ -> totalSpanCount }
                }
                items.forEach { media ->
                    searchLayout {
                        id(media.idAniList)
                        animeInfo(media)
                        clickListener { view ->
                            view.navigateSafe(SearchFragmentDirections.exploreToDetails(media, 0))
                            analytics.selectAnime(media.idAniList, source = "browse")
                        }
                    }
                }
            }
        }
    }

    // Browse grid until the query is long enough to search; then sort chips + results.
    private fun showMode(query: String) {
        val searching = query.trim().length >= MIN_QUERY_LENGTH
        binding?.apply {
            browseRecycler.isVisible = !searching
            searchRecycler.isVisible = searching
            sortRow.isVisible = searching
            if (!searching) noResults.isVisible = false
        }
    }

    private fun RecyclerView.hideKeyboardOnDrag() =
        addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(
                    recyclerView: RecyclerView,
                    newState: Int,
                ) {
                    if (newState == RecyclerView.SCROLL_STATE_DRAGGING) dismissKeyboard(binding?.mainSearch)
                }
            },
        )

    override fun onPause() {
        dismissKeyboard(binding?.mainSearch)
        super.onPause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    private companion object {
        const val GRID_COLUMNS = 3
    }
}
