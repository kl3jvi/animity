package com.kl3jvi.animity.domain.model

import android.os.Parcelable
import com.kl3jvi.animity.utils.displayInDayDateTimeFormat
import kotlinx.parcelize.Parcelize

@Parcelize
data class AniListMedia(
    val idAniList: Int = 0,
    val idMal: Int? = null,
    val title: MediaTitle = MediaTitle(),
    val type: MediaType? = null,
    val format: MediaFormat? = null,
    val status: MediaStatus? = null,
    val nextAiringEpisode: Int? = null,
    val description: String = "",
    val startDate: FuzzyDate? = null,
    val endDate: FuzzyDate? = null,
    val season: MediaSeason? = null,
    val seasonYear: Int? = null,
    val episodes: Int? = null,
    val duration: Int? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val countryOfOrigin: String? = null,
    val isLicensed: Boolean? = null,
    val source: MediaSource? = null,
    val streamingEpisode: List<Episodes>? = null,
    val coverImage: MediaCoverImage = MediaCoverImage(),
    val bannerImage: String = "",
    val genres: List<Genre> = listOf(),
    val synonyms: List<String> = listOf(),
    val averageScore: Int = 0,
    val meanScore: Int = 0,
    val popularity: Int = 0,
    val trending: Int = 0,
    val favourites: Int = 0,
    var isFavourite: Boolean = false,
    val isAdult: Boolean = false,
    val siteUrl: String = "",
    val mediaListEntry: MediaStatusAnimity? = null,
    /** Full list entry; only the details query loads it. */
    val listEntry: ListEntry? = null,
) : Parcelable {
    fun getGenresToString(): String {
        return if (genres.size < 3) {
            genres.joinToString { it.name }
        } else if (genres.size > 3) {
            genres.subList(0, 2).joinToString { it.name }
        } else {
            genres.joinToString { it.name }
        }
    }

    /** "2023  ·  TV  ·  12 eps  ·  84%" for hero/details meta rows. */
    fun getMetaLine(): String =
        listOfNotNull(
            (seasonYear ?: startDate?.year)?.toString(),
            format?.rawValue?.replace('_', ' '),
            episodes?.takeIf { it > 1 }?.let { "$it eps" },
            averageScore.takeIf { it > 0 }?.let { "$it%" },
        ).joinToString("  ·  ")

    fun getDateTimeStringFormat(): String? {
        return nextAiringEpisode.takeIf {
            it != null
        }?.run(::displayInDayDateTimeFormat)
    }

    fun isMovie() = format?.name == "MOVIE"
}
