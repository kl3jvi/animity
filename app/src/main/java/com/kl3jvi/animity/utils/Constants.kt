package com.kl3jvi.animity.utils

import android.view.View
import com.google.android.material.snackbar.Snackbar

class Constants {
    companion object {
        const val EPISODE_URL: String = "EPISODE_URL"
        const val ANIME_TITLE: String = "ANIME_TITLE"
        const val EPISODE_DETAILS: String = "episodeInfo"
        const val ANILIST_ID = "anilist_id"
        const val THUMBNAIL = "thumbnail"

        // Base URLS
        const val ANILIST_API_URL = "https://graphql.anilist.co"

        val String.Companion.Empty get() = ""

        fun showSnack(
            view: View?,
            message: String?,
        ) {
            view?.let {
                val snack =
                    Snackbar.make(view, message ?: "Error Occurred", Snackbar.LENGTH_LONG)
                if (!snack.isShown) {
                    snack.show()
                }
            }
        }
    }
}
