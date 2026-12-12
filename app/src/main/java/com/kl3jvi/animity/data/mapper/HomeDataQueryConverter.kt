package com.kl3jvi.animity.data.mapper

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.HomeDataQuery
import com.kl3jvi.animity.HomeGenresQuery
import com.kl3jvi.animity.R
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.domain.model.MediaStatusAnimity
import com.kl3jvi.animity.MediaDetailsQuery
import com.kl3jvi.animity.domain.model.Episodes
import com.kl3jvi.animity.domain.model.FuzzyDate
import com.kl3jvi.animity.domain.model.Genre
import com.kl3jvi.animity.data.model.ui_models.HomeData
import com.kl3jvi.animity.data.model.ui_models.HomeRow
import com.kl3jvi.animity.domain.model.MediaCoverImage
import com.kl3jvi.animity.domain.model.MediaTitle
import com.kl3jvi.animity.data.model.ui_models.Review
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.model.ui_models.UserAvatar
import com.kl3jvi.animity.fragment.HomeMedia

/**
 * Lays out the home page. Every anime appears once across the hero, Top 10 and the personal rows:
 * the hero takes the viewer's best recommendations, "Because you watched" the largest group of
 * recommendations from one show, and "Recommended for you" the rest.
 */
fun ApolloResponse<HomeDataQuery.Data>.convert(): HomeData {
    val data = data
    val trending = data?.trendingAnime?.media.toMediaList { it.homeMedia }
    val topTen = trending.take(TOP_TEN)

    // Recommendations come from anime on the viewer's list; skip what they've already added.
    val recommendations =
        data?.recommended?.recommendations.orEmpty().filterNotNull()
            .filter { it.mediaRecommendation?.homeMedia?.mediaListEntry == null }
            .mapNotNull { rec ->
                val source = rec.media ?: return@mapNotNull null
                val media = rec.mediaRecommendation?.homeMedia ?: return@mapNotNull null
                Triple(source.id, source.title?.userPreferred.orEmpty(), media.convert())
            }
            .distinctBy { it.third.idAniList }
            .filter { (_, _, media) -> topTen.none { it.idAniList == media.idAniList } }

    val seasonal = data?.seasonal?.media.toMediaList { it.homeMedia }.without(topTen)
    val hero =
        (recommendations.map { it.third } + seasonal)
            .filter { it.coverImage.extraLarge.isNotEmpty() }
            .distinctBy(AniListMedia::idAniList)
            .take(HERO_SIZE)
    val unusedRecommendations = recommendations.filter { rec -> hero.none { it.idAniList == rec.third.idAniList } }

    // The show behind the most remaining recommendations gets its own row.
    val becauseYouWatched =
        unusedRecommendations.groupBy { it.first }.values
            .maxByOrNull { it.size }
            ?.takeIf { it.size >= MIN_ROW_SIZE }
    val recommendedForYou = unusedRecommendations.filterNot { becauseYouWatched?.contains(it) == true }

    val rows =
        listOfNotNull(
            becauseYouWatched?.let {
                HomeRow("because", R.string.row_because_you_watched, it.map { rec -> rec.third }, titleArg = it.first().second)
            },
            HomeRow("recommended", R.string.row_recommended, recommendedForYou.map { it.third }),
            HomeRow("season", R.string.row_this_season, seasonal.without(hero)),
            HomeRow("trending", R.string.row_trending, trending.drop(TOP_TEN)),
            HomeRow("upcoming", R.string.row_coming_soon, data?.upcoming?.media.toMediaList { it.homeMedia }),
            HomeRow("popular", R.string.row_popular, data?.popularAnime?.media.toMediaList { it.homeMedia }),
            HomeRow("movies", R.string.row_movies, data?.movies?.media.toMediaList { it.homeMedia }),
        ).filter { it.items.size >= MIN_ROW_SIZE }

    return HomeData(
        hero = hero,
        topTen = topTen,
        rows = rows,
        review = data?.review?.reviews?.mapNotNull { it.convert() }.orEmpty(),
        favouriteGenres = data?.viewer?.statistics?.anime?.genres.orEmpty().mapNotNull { it?.genre },
    )
}

/** Adds a row per favourite genre, after Trending, leaving out anime already on the page. */
fun HomeData.withGenreRows(response: ApolloResponse<HomeGenresQuery.Data>): HomeData {
    val shown = allMedia
    val genreRows =
        listOf(
            response.data?.firstGenre?.media.toMediaList { it.homeMedia },
            response.data?.secondGenre?.media.toMediaList { it.homeMedia },
        ).zip(favouriteGenres)
            .map { (media, genre) ->
                HomeRow("genre_$genre", R.string.row_genre_picks, media.without(shown), titleArg = genre)
            }
            .filter { it.items.size >= MIN_ROW_SIZE }
    val afterTrending = rows.indexOfFirst { it.key == "trending" } + 1
    return copy(rows = rows.take(afterTrending) + genreRows + rows.drop(afterTrending))
}

// Each aliased page has its own generated item type; all of them carry the HomeMedia fragment.
private fun <T : Any> List<T?>?.toMediaList(homeMedia: (T) -> HomeMedia): List<AniListMedia> =
    orEmpty().filterNotNull().map { homeMedia(it).convert() }

private fun List<AniListMedia>.without(other: List<AniListMedia>) =
    filter { media -> other.none { it.idAniList == media.idAniList } }

private const val TOP_TEN = 10
private const val HERO_SIZE = 6
private const val MIN_ROW_SIZE = 4

fun HomeDataQuery.Review1?.convert(): Review {
    return Review(
        id = this?.id ?: 0,
        userId = this?.userId ?: 0,
        mediaId = this?.mediaId ?: 0,
        mediaType = this?.mediaType.toDomain(),
        summary = this?.summary.orEmpty(),
        body = this?.body.orEmpty(),
        rating = this?.rating ?: 0,
        ratingAmount = this?.ratingAmount ?: 0,
        score = this?.score ?: 0,
        user =
        User(
            id = this?.user?.id ?: 0,
            name = this?.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this?.user?.avatar?.large.orEmpty(),
                this?.user?.avatar?.medium.orEmpty(),
            ),
        ),
        aniListMedia =
        AniListMedia(
            idAniList = this?.media?.homeMedia?.id ?: 0,
            title = MediaTitle(userPreferred = this?.media?.homeMedia?.title?.userPreferred.orEmpty()),
            bannerImage = this?.media?.homeMedia?.bannerImage.orEmpty(),
            coverImage =
            MediaCoverImage(
                large = this?.media?.homeMedia?.coverImage?.large.orEmpty(),
            ),
        ),
    )
}

fun HomeMedia?.convert(): AniListMedia {
    return AniListMedia(
        idAniList = this?.id ?: 0,
        idMal = this?.idMal,
        title = MediaTitle(userPreferred = this?.title?.userPreferred.orEmpty()),
        type = this?.type.toDomain(),
        format = this?.format.toDomain(),
        episodes = this?.episodes,
        isFavourite = this?.isFavourite ?: false,
        nextAiringEpisode = this?.nextAiringEpisode?.airingAt,
        status = this?.status.toDomain(),
        startDate =
        if (this?.startDate?.year != null) {
            FuzzyDate(this.startDate.year, this.startDate.month, this.startDate.day)
        } else {
            null
        },
        coverImage =
        MediaCoverImage(
            this?.coverImage?.extraLarge.orEmpty(),
            this?.coverImage?.large.orEmpty(),
            this?.coverImage?.medium.orEmpty(),
        ),
        bannerImage = this?.bannerImage.orEmpty(),
        genres = this?.genres?.mapNotNull { Genre(name = it.orEmpty()) } ?: emptyList(),
        averageScore = this?.averageScore ?: 0,
        favourites = this?.favourites ?: 0,
        mediaListEntry = MediaStatusAnimity.stringToMediaListStatus(this?.mediaListEntry?.status?.rawValue),
    )
}

fun MediaDetailsQuery.Media?.toAniListMedia(): AniListMedia? {
    val base = this?.homeMedia?.convert() ?: return null
    return base.copy(
        description = description.orEmpty(),
        listEntry = listEntry?.listEntry?.toDomain(),
        streamingEpisode = streamingEpisodes?.mapNotNull { episode ->
            Episodes(
                title = episode?.title,
                thumbnail = episode?.thumbnail,
                url = episode?.url,
            )
        },
    )
}
