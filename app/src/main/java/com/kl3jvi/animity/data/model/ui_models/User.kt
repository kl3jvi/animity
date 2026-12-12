package com.kl3jvi.animity.data.model.ui_models

import android.os.Parcelable
import com.kl3jvi.animity.type.ModRole
import kotlinx.parcelize.Parcelize

@Parcelize
data class User(
    val id: Int = 0,
    val name: String = "",
    val about: String = "",
    val avatar: UserAvatar = UserAvatar(),
    val bannerImage: String = "",
    var isFollowing: Boolean = false,
    val isFollower: Boolean = false,
    val isBlocked: Boolean = false,
    val unreadNotificationCount: Int = 0,
    val siteUrl: String = "",
    val donatorTier: Int = 0,
    val donatorBadge: String = "",
    val moderatorRoles: List<ModRole> = listOf(),
    val stats: AnimeStats = AnimeStats(),
) : Parcelable {
    override fun toString(): String {
        return name.toString()
    }

    fun followState() =
        if (isFollowing) {
            "Following"
        } else {
            "Follow"
        }

    fun followsMe() = if (isFollower) "$name follows you" else "$name does not follows you"
}

/** The user's AniList anime statistics, shown in the profile header. */
@Parcelize
data class AnimeStats(
    val count: Int = 0,
    val episodesWatched: Int = 0,
    val minutesWatched: Int = 0,
    val meanScore: Double = 0.0,
) : Parcelable {
    fun countText() = "%,d".format(count)

    fun episodesText() = "%,d".format(episodesWatched)

    fun daysText() = "%.1f".format(minutesWatched / MINUTES_PER_DAY)

    fun meanScoreText() = if (meanScore > 0) "%.1f".format(meanScore) else "–"

    private companion object {
        const val MINUTES_PER_DAY = 1440.0
    }
}
