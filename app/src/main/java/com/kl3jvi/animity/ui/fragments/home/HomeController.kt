package com.kl3jvi.animity.ui.fragments.home

import android.content.res.Resources
import android.view.View
import androidx.lifecycle.LifecycleOwner
import com.airbnb.epoxy.Carousel
import com.airbnb.epoxy.EpoxyController
import com.airbnb.epoxy.carousel
import com.kl3jvi.animity.BuildConfig
import com.kl3jvi.animity.CardAnimeBindingModel_
import com.kl3jvi.animity.ContinueWatchingBindingModel_
import com.kl3jvi.animity.R
import com.kl3jvi.animity.TopTenBindingModel_
import com.kl3jvi.animity.TopViewBindingModel_
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.data.model.ui_models.HomeData
import com.kl3jvi.animity.data.model.ui_models.HomeRow
import com.kl3jvi.animity.data.model.ui_models.VersionInfo
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.domain.model.ContinueWatching
import com.kl3jvi.animity.newUpdate
import com.kl3jvi.animity.title
import com.kl3jvi.animity.utils.epoxy.AutoScrollCarouselModel
import com.kl3jvi.animity.utils.navigateSafe
import com.kl3jvi.animity.vertical

/** Items shown in the hero pager, in page order. */

fun EpoxyController.buildCarouselModel(
    homeData: HomeData,
    lifecycleOwner: LifecycleOwner,
    onHeroPageSettled: (Int) -> Unit,
    analytics: Analytics,
) {
    AutoScrollCarouselModel(lifecycleOwner, onHeroPageSettled).id("carousel_top_view")
        .models(homeData.hero.modelTopView(analytics))
        .paddingDp(0)
        .addTo(this)
}

fun EpoxyController.buildTopTen(
    list: List<AniListMedia>,
    title: String,
    analytics: Analytics,
) {
    if (list.isEmpty()) return
    title {
        id("title_top_ten")
        title(title)
        seeAll(false)
    }
    carousel {
        id("carousel_top_ten")
        padding(rowPadding)
        models(
            list.take(10).mapIndexed { index, media ->
                TopTenBindingModel_().id("top_ten_${media.idAniList}")
                    .rank((index + 1).toString())
                    .animeInfo(media)
                    .clickListener { view -> openDetails(view, media, analytics, source = "top_ten") }
            },
        )
    }
}

fun EpoxyController.buildRow(
    row: HomeRow,
    title: String,
    analytics: Analytics,
) {
    title {
        id("title_${row.key}")
        title(title)
        seeAll(true)
        clickListener { view -> view.navigateSafe(HomeFragmentDirections.toSeeAll(title)) }
    }
    carousel {
        id("carousel_${row.key}")
        padding(rowPadding)
        models(row.items.modelCardAnime(analytics, source = row.key))
    }
}

fun EpoxyController.buildVerticalLayout(
    homeData: HomeData,
    title: String,
) {
    if (homeData.review.isEmpty()) return
    title {
        id("title_reviews")
        title(title)
        seeAll(false)
    }
    homeData.run(HomeData::review).sortedByDescending { it.score / 20 }.forEach { media ->
        vertical {
            id(media.mediaId)
            animeInfo(media)
            clickListener { view ->
                HomeFragmentDirections.toReviews(media).also { view.navigateSafe(it) }
            }
            userClickListener { view ->
                HomeFragmentDirections.toTheirProfile(media.user.name, media.user)
                    .also { view.navigateSafe(it) }
            }
        }
    }
}

fun EpoxyController.buildHome(
    homeData: HomeData,
    continueWatching: List<ContinueWatching>,
    resources: Resources,
    analytics: Analytics,
    lifecycleOwner: LifecycleOwner,
    onHeroPageSettled: (Int) -> Unit,
    onClickListener: (View, VersionInfo) -> Unit,
) {
    buildCarouselModel(homeData, lifecycleOwner, onHeroPageSettled, analytics)
    buildNewUpdate(homeData, onClickListener)
    buildContinueWatching(continueWatching, resources.getString(R.string.continue_watching), analytics)
    buildTopTen(homeData.topTen, resources.getString(R.string.top_ten_today), analytics)
    homeData.rows.forEach { row -> buildRow(row, row.title(resources), analytics) }
    buildVerticalLayout(homeData, resources.getString(R.string.row_reviews))
}

/** Anime the viewer is part-way through on AniList; a tap opens details at the next episode. */
fun EpoxyController.buildContinueWatching(
    items: List<ContinueWatching>,
    title: String,
    analytics: Analytics,
) {
    if (items.isEmpty()) return
    title {
        id("title_continue_watching")
        title(title)
        seeAll(false)
    }
    carousel {
        id("carousel_continue_watching")
        padding(rowPadding)
        models(
            items.map { item ->
                ContinueWatchingBindingModel_().id("continue_${item.media.idAniList}")
                    .item(item)
                    .clickListener { view ->
                        val toNextEpisode = HomeFragmentDirections.toDetails(item.media, item.nextEpisode)
                        view.navigateSafe(toNextEpisode)
                        analytics.selectAnime(item.media.idAniList, source = "continue_watching")
                    }
            },
        )
    }
}

fun EpoxyController.buildNewUpdate(
    homeData: HomeData,
    onClickListener: (View, VersionInfo) -> Unit,
) {
    val upInfo = homeData.updateInfo ?: return
    val animityInfo = upInfo.Animity ?: return
    val universalInfo = animityInfo.universal ?: return

    if (universalInfo.versionCode > BuildConfig.VERSION_CODE) {
        newUpdate {
            id("new_update")
            updateInfo(universalInfo)
            clickListener { view ->
                onClickListener(view, upInfo)
            }
        }
    }
}

fun List<AniListMedia>.modelCardAnime(
    analytics: Analytics,
    source: String,
): List<CardAnimeBindingModel_> {
    return map { media ->
        CardAnimeBindingModel_().id(media.idAniList).clickListener { view ->
            openDetails(view, media, analytics, source)
        }.animeInfo(media)
    }
}

/** [source] names where on Home the anime was opened from: a row key, "hero" or "top_ten". */
private fun openDetails(
    view: View,
    media: AniListMedia,
    analytics: Analytics,
    source: String,
) {
    view.navigateSafe(HomeFragmentDirections.toDetails(media, 0))
    analytics.selectAnime(media.idAniList, source)
}

// Rows start flush with the 16dp section titles; cards carry their own end margin.
internal val rowPadding = Carousel.Padding.dp(16, 0, 6, 0, 0)

fun List<AniListMedia>.modelTopView(analytics: Analytics): List<TopViewBindingModel_> {
    return map { media ->
        TopViewBindingModel_().id(media.idAniList).clickListener { view ->
            openDetails(view, media, analytics, source = "hero")
        }.animeInfo(media)
    }
}
