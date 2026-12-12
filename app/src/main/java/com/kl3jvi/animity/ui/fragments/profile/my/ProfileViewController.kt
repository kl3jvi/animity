package com.kl3jvi.animity.ui.fragments.profile.my

import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.navigation.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.epoxy.EpoxyController
import com.airbnb.epoxy.carousel
import com.google.android.material.appbar.MaterialToolbar
import com.kl3jvi.animity.CardAnimeBindingModel_
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.model.ui_models.ProfileData
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.noAnime
import com.kl3jvi.animity.profileCard
import com.kl3jvi.animity.title
import com.kl3jvi.animity.ui.fragments.home.rowPadding
import com.kl3jvi.animity.ui.fragments.profile.their.TheirProfileDirections
import com.kl3jvi.animity.utils.navigateSafe

const val DEFAULT_COVER = "https://bit.ly/3p6DE28"

fun EpoxyController.buildProfile(
    profileType: ProfileType,
    userData: ProfileData?,
    listener: (View) -> Unit = {},
) {
    profileCard {
        id(userData?.userData?.id)
        userData?.userData?.let {
            backgroundImage(it.bannerImage.ifEmpty(::DEFAULT_COVER))
            userData(it)
            state(userData.followState.first)
            textState(userData.followState.second)
            followButtonShow(profileType)
            clickListener(listener)
        }
    }
    userData?.profileRow?.forEach { profileRow ->
        title {
            id(profileRow.title)
            title(profileRow.title)
        }
        carousel {
            id("carousel_${profileRow.title}")
            padding(rowPadding)
            models(profileRow.anime.modelCardAnimeProfile(profileType))
        }
    } ?: noAnime { id("no_anime") }
}

// A function that takes a list of AniListMedia and returns a list of CardAnimeBindingModel_
fun List<AniListMedia>.modelCardAnimeProfile(profileType: ProfileType): List<CardAnimeBindingModel_> {
    return map { media ->
        CardAnimeBindingModel_()
            .id(media.idAniList)
            .clickListener { view ->
                val direction =
                    when (profileType) {
                        ProfileType.ME -> ProfileFragmentDirections.profileToDetails(media, 0)
                        ProfileType.OTHER -> TheirProfileDirections.theirProfileToDetails(media, 0)
                    }
                view.navigateSafe(direction)
            }.animeInfo(media)
    }
}

/**
 * Profile toolbar sits over the banner: pushed below the status bar, transparent at the top,
 * fading to solid once the banner has mostly scrolled away. [title] (the user's name) slides
 * in once the header's own name has scrolled under the bar. Back pops the profile.
 */
fun MaterialToolbar.attachToProfileList(
    list: RecyclerView,
    title: TextView,
) {
    setNavigationOnClickListener { findNavController().popBackStack() }
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
        insets
    }
    val solid = ContextCompat.getColor(context, R.color.colorPrimary)
    list.addOnScrollListener(
        object : RecyclerView.OnScrollListener() {
            override fun onScrolled(
                recyclerView: RecyclerView,
                dx: Int,
                dy: Int,
            ) {
                val fadeDistance = height * 2f
                val scrolled = recyclerView.computeVerticalScrollOffset() / fadeDistance
                val fraction = scrolled.coerceIn(0f, 1f)
                setBackgroundColor(ColorUtils.setAlphaComponent(solid, (fraction * 255).toInt()))
                showTitle(title, headerNameIsHidden(recyclerView))
            }
        },
    )
}

/** True once the header's name (or the whole header) is above the toolbar's bottom edge. */
private fun MaterialToolbar.headerNameIsHidden(list: RecyclerView): Boolean {
    // List and toolbar share the fragment's top edge, so list coordinates are toolbar coordinates.
    val header = list.findViewHolderForAdapterPosition(0)?.itemView ?: return true
    val name = header.findViewById<View>(R.id.username) ?: return true
    return header.top + (name.parent as View).top + name.bottom < bottom
}

private fun showTitle(
    title: TextView,
    show: Boolean,
) {
    val shown = title.tag == true
    if (show == shown) return
    title.tag = show
    val offset = title.resources.displayMetrics.density * TITLE_SLIDE_DP
    title.animate().cancel()
    if (show) title.translationY = offset
    title.animate()
        .alpha(if (show) 1f else 0f)
        .translationY(if (show) 0f else offset)
        .setDuration(TITLE_ANIM_MS)
        .start()
}

private const val TITLE_SLIDE_DP = 12
private const val TITLE_ANIM_MS = 180L

enum class ProfileType {
    ME,
    OTHER,
}
