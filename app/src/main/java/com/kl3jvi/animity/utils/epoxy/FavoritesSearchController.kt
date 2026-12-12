package com.kl3jvi.animity.utils.epoxy

import androidx.navigation.findNavController
import com.airbnb.epoxy.EpoxyModel
import com.airbnb.epoxy.paging3.PagingDataEpoxyController
import com.kl3jvi.animity.SearchLayoutBindingModel_
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.ui.fragments.favorites.FavoritesFragmentDirections
import com.kl3jvi.animity.utils.logError

class FavoritesSearchController(private val analytics: Analytics) :
    PagingDataEpoxyController<AniListMedia>() {
    /**
     * It creates a new EpoxyModel for each item in the list.
     *
     * @param currentPosition Int - The current position of the item in the list
     * @param item AniListMedia? - The item that is being bound to the view.
     * @return A EpoxyModel<*>
     */
    override fun buildItemModel(
        currentPosition: Int,
        item: AniListMedia?,
    ): EpoxyModel<*> {
        return SearchLayoutBindingModel_().id(item?.idAniList).clickListener { view ->
            try {
                item?.let {
                    val directions =
                        FavoritesFragmentDirections.favoriteToDetails(item, 0)
                    view.findNavController().navigate(directions)
                    analytics.selectAnime(item.idAniList, source = "favorites")
                }
            } catch (e: Exception) {
                logError(e)
            }
        }.animeInfo(item)
    }
}
