package com.kl3jvi.animity.analytics

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.FirebaseAnalytics.Event
import com.google.firebase.analytics.FirebaseAnalytics.Param
import com.google.firebase.analytics.ParametersBuilder
import com.google.firebase.analytics.logEvent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Every analytics event the app sends. Collection is switched per build type in the manifest
 * (`analyticsEnabled`): off in debug, so test runs never reach the production dashboards.
 *
 * Names follow Firebase's recommended events where one fits (login, search, select_content,
 * tutorial_complete); anime are identified by their AniList id.
 */
@Singleton
class Analytics
@Inject
constructor(
    private val firebase: FirebaseAnalytics,
) {
    /** Screens are logged by hand; automatic screen reporting is off in the manifest. */
    fun screen(
        name: String,
        screenClass: String,
    ) = log(Event.SCREEN_VIEW) {
        param(Param.SCREEN_NAME, name)
        param(Param.SCREEN_CLASS, screenClass)
    }

    fun login() = log(Event.LOGIN) { param(Param.METHOD, "anilist") }

    fun logout() = log("logout")

    fun onboardingComplete(skipped: Boolean) = log(Event.TUTORIAL_COMPLETE) { param("skipped", skipped.toString()) }

    /** An anime opened from a list; [source] says which one, e.g. a home row key or "search". */
    fun selectAnime(
        animeId: Int,
        source: String,
    ) = log(Event.SELECT_CONTENT) {
        param(Param.CONTENT_TYPE, "anime")
        param(Param.ITEM_ID, animeId.toString())
        param("source", source)
    }

    fun search(term: String) = log(Event.SEARCH) { param(Param.SEARCH_TERM, term.take(MAX_VALUE_LENGTH)) }

    fun playEpisode(
        animeId: Int,
        episode: Int?,
        offline: Boolean,
    ) = log("play_episode") {
        anime(animeId, episode)
        param("offline", offline.toString())
    }

    /** The episode was watched far enough to count as watched (the same point that syncs AniList). */
    fun episodeComplete(
        animeId: Int,
        episode: Int?,
    ) = log("episode_complete") { anime(animeId, episode) }

    fun castStart(animeId: Int) = log("cast_start") { anime(animeId, null) }

    fun pipStart(animeId: Int) = log("pip_start") { anime(animeId, null) }

    fun favorite(
        animeId: Int,
        added: Boolean,
    ) = log(if (added) "favorite_add" else "favorite_remove") { anime(animeId, null) }

    /** A My List save; [status] is the AniList status, e.g. WATCHING or PLANNING. */
    fun listSave(
        animeId: Int,
        status: String,
    ) = log("list_save") {
        anime(animeId, null)
        param("status", status)
    }

    fun listRemove(animeId: Int) = log("list_remove") { anime(animeId, null) }

    fun download(
        animeId: Int,
        episode: Int?,
    ) = log("download_start") { anime(animeId, episode) }

    fun donate() = log("donate_click")

    private fun ParametersBuilder.anime(
        animeId: Int,
        episode: Int?,
    ) {
        param("anime_id", animeId.toLong())
        episode?.let { param("episode", it.toLong()) }
    }

    private fun log(
        event: String,
        params: ParametersBuilder.() -> Unit = {},
    ) = firebase.logEvent(event, params)

    private companion object {
        /** Firebase drops parameter values longer than 100 characters. */
        const val MAX_VALUE_LENGTH = 100
    }
}
