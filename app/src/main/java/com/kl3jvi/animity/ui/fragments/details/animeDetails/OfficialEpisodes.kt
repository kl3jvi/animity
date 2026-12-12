package com.kl3jvi.animity.ui.fragments.details.animeDetails

import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.Episodes
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val numberedTitle = Regex("""\bEpisode\s+(\d+(?:\.\d+)?)\b""", RegexOption.IGNORE_CASE)

internal fun episodesWithOfficialLinks(provider: List<EpisodeModel>, listings: List<Episodes>): List<EpisodeModel> {
    val official = listings.asReversed().mapNotNull { listing ->
        val url = listing.url?.toHttpUrlOrNull() ?: return@mapNotNull null
        val title = listing.title.orEmpty().trim()
        val number = numberedTitle.find(title)?.groupValues?.get(1)
        EpisodeModel(
            episodeNumber = number?.let { "Episode $it" } ?: title.ifBlank { url.host },
            episodeName = if (number == null) "" else title.substringAfter(" - ", ""),
            episodeUrl = "",
            thumb = listing.thumbnail.orEmpty(),
            officialUrl = url.toString(),
        )
    }.distinctBy { it.officialUrl }
    if (provider.isEmpty()) return official
    val byNumber = official.associateBy { it.episodeNumber }
    return provider.map { episode ->
        episode.copy(officialUrl = byNumber[episode.episodeNumber]?.officialUrl)
    }
}
