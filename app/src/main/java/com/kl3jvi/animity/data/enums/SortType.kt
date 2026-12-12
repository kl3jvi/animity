package com.kl3jvi.animity.data.enums

import com.kl3jvi.animity.type.MediaSort

enum class SortType {
    TITLE,
    START_DATE,
    POPULARITY,
    AVERAGE_SCORE,
    TRENDING,
    FAVOURITES,
    EPISODES,
    ;

    // Highest/newest first, as users expect from a sort chip; title stays A–Z.
    fun toMediaSort(): MediaSort {
        return when (this) {
            TITLE -> MediaSort.TITLE_ENGLISH
            START_DATE -> MediaSort.START_DATE_DESC
            POPULARITY -> MediaSort.POPULARITY_DESC
            AVERAGE_SCORE -> MediaSort.SCORE_DESC
            TRENDING -> MediaSort.TRENDING_DESC
            FAVOURITES -> MediaSort.FAVOURITES_DESC
            EPISODES -> MediaSort.EPISODES_DESC
        }
    }
}
