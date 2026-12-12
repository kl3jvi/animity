package com.kl3jvi.animity.data.mapper

import com.apollographql.apollo.api.ApolloResponse
import com.kl3jvi.animity.AnimeListCollectionQuery
import com.kl3jvi.animity.UserQuery
import com.kl3jvi.animity.data.model.ui_models.AnimeStats
import com.kl3jvi.animity.data.model.ui_models.ProfileRow
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.model.ui_models.UserAvatar
import com.kl3jvi.animity.domain.model.AniListMedia

fun ApolloResponse<UserQuery.Data>.convert(): User {
    val userData = this.data?.user ?: return User()
    return User(
        userData.id,
        userData.name,
        userData.about.orEmpty(),
        UserAvatar(
            userData.avatar?.large.orEmpty(),
            userData.avatar?.medium.orEmpty(),
        ),
        userData.bannerImage.orEmpty(),
        userData.isFollowing ?: false,
        userData.isFollower ?: false,
        stats = userData.statistics?.anime.toStats(),
    )
}

private fun UserQuery.Anime?.toStats() =
    AnimeStats(
        count = this?.count ?: 0,
        episodesWatched = this?.episodesWatched ?: 0,
        minutesWatched = this?.minutesWatched ?: 0,
        meanScore = this?.meanScore ?: 0.0,
    )

fun ApolloResponse<AnimeListCollectionQuery.Data>.convert(): List<ProfileRow> {
    return this.data?.media?.lists?.mapNotNull {
        ProfileRow(
            it?.name.orEmpty(),
            it?.entries.convert(),
        )
    } ?: emptyList()
}

private fun List<AnimeListCollectionQuery.Entry?>?.convert(): List<AniListMedia> {
    return this?.mapNotNull {
        it?.media?.homeMedia.convert()
    } ?: emptyList()
}
