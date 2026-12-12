package com.kl3jvi.animity.utils.epoxy

import androidx.navigation.findNavController
import com.airbnb.epoxy.EpoxyModel
import com.airbnb.epoxy.paging3.PagingDataEpoxyController
import com.kl3jvi.animity.GridHeaderBindingModel_
import com.kl3jvi.animity.SearchLayoutBindingModel_
import com.kl3jvi.animity.SearchSuggestionBindingModel_
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.repository.SearchResult
import com.kl3jvi.animity.ui.fragments.search.SearchFragmentDirections
import com.kl3jvi.animity.utils.logError

class PagingSearchController(
    private val analytics: Analytics,
    private val myId: Int,
    private val topResultsTitle: String,
) : PagingDataEpoxyController<SearchResult>() {
    override fun buildItemModel(
        currentPosition: Int,
        item: SearchResult?,
    ): EpoxyModel<*> {
        return when (item) {
            is SearchResult.Media -> {
                createAnimeModel(item.media)
            }
            is SearchResult.User -> {
                createUserModel(item.user, myId)
            }
            else -> createAnimeModel(null)
        }
    }

    private fun createAnimeModel(item: AniListMedia?): EpoxyModel<*> {
        return SearchLayoutBindingModel_()
            .id(item?.idAniList)
            .clickListener { view ->
                try {
                    item?.let {
                        val directions =
                            SearchFragmentDirections.exploreToDetails(item, 0)
                        view.findNavController().navigate(directions)
                        analytics.selectAnime(item.idAniList, source = "search")
                    }
                } catch (e: Exception) {
                    logError(e)
                }
            }.animeInfo(item)
    }

    private fun createUserModel(
        item: User?,
        myId: Int,
    ): EpoxyModel<*> {
        return SearchSuggestionBindingModel_()
            .id(item?.id)
            .clickListener { view ->
                try {
                    item?.let {
                        val directions =
                            if (item.id == myId) {
                                SearchFragmentDirections.toMyProfile(item)
                            } else {
                                SearchFragmentDirections.toTheirProfile(item, item.name)
                            }
                        view.findNavController().navigate(directions)
                    }
                } catch (e: Exception) {
                    logError(e)
                }
            }
            .user(item)
            // Users get a full-width row; titles fill one grid cell each.
            .spanSizeOverride { totalSpanCount, _, _ -> totalSpanCount }
    }

    // "Top results" heading above the grid, only once there is something to show.
    override fun addModels(models: List<EpoxyModel<*>>) {
        if (models.isNotEmpty()) {
            GridHeaderBindingModel_().id("top_results").title(topResultsTitle)
                .spanSizeOverride { totalSpanCount, _, _ -> totalSpanCount }
                .addTo(this)
        }
        super.addModels(models)
    }
}
