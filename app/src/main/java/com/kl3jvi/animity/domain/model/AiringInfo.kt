package com.kl3jvi.animity.domain.model

import android.os.Parcelable
import android.text.format.DateUtils
import com.kl3jvi.animity.domain.model.AniListMedia
import kotlinx.parcelize.Parcelize

@Parcelize
data class AiringInfo(
    val airsAt: Int?,
    val media: AniListMedia? = AniListMedia(),
    val episode: Int?,
) : Parcelable {
    fun getEpisodeTitle() = "Episode $episode"

    fun time(): String {
        val timeInMillis = airsAt?.times(1000L) ?: System.currentTimeMillis()
        if (timeInMillis <= System.currentTimeMillis()) {
            return "Aired"
        }
        return DateUtils.getRelativeTimeSpanString(
            timeInMillis,
            System.currentTimeMillis(),
            DateUtils.HOUR_IN_MILLIS,
        ).toString()
    }
}
