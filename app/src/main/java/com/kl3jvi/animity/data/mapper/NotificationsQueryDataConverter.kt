package com.kl3jvi.animity.data.mapper

import com.kl3jvi.animity.NotificationsQuery
import com.kl3jvi.animity.data.enums.NotificationType
import com.kl3jvi.animity.data.enums.PagingDataItem
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.domain.model.FuzzyDate
import com.kl3jvi.animity.domain.model.Genre
import com.kl3jvi.animity.domain.model.MediaCoverImage
import com.kl3jvi.animity.domain.model.MediaTitle
import com.kl3jvi.animity.data.model.ui_models.Notification
import com.kl3jvi.animity.data.model.ui_models.User
import com.kl3jvi.animity.data.model.ui_models.UserAvatar

fun NotificationsQuery.Data.convert(): List<PagingDataItem> {
    return page?.notifications?.mapNotNull { notification ->
        notification?.toNotificationItem()
    }.orEmpty()
}

fun Notification.sectionTitle(): String =
    when (type) {
        is NotificationType.Airing -> "Airing"
        is NotificationType.Following -> "Following"
        is NotificationType.Activity -> "Activity"
        is NotificationType.Threads -> "Threads"
        NotificationType.Unknown -> "Unknown"
    }

private fun NotificationsQuery.Notification.toNotificationItem(): PagingDataItem.NotificationItem? {
    val notification = when {
        onAiringNotification != null -> onAiringNotification.toNotification()
        onFollowingNotification != null -> onFollowingNotification.toNotification()
        onActivityLikeNotification != null -> onActivityLikeNotification.toNotification()
        onActivityMessageNotification != null -> onActivityMessageNotification.toNotification()
        onActivityMentionNotification != null -> onActivityMentionNotification.toNotification()
        onActivityReplyNotification != null -> onActivityReplyNotification.toNotification()
        onThreadCommentMentionNotification != null -> onThreadCommentMentionNotification.toNotification()
        onThreadCommentReplyNotification != null -> onThreadCommentReplyNotification.toNotification()
        else -> return null
    }
    return PagingDataItem.NotificationItem(notification)
}

private fun NotificationsQuery.OnThreadCommentReplyNotification.toNotification() =
    Notification(
        id = this.id,
        episode = null,
        createdAt = createdAt,
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        contexts = listOf(this.context),
        type = NotificationType.Threads,
    )

private fun NotificationsQuery.OnThreadCommentMentionNotification.toNotification() =
    Notification(
        type = NotificationType.Threads,
        id = this.id,
        episode = null,
        contexts = listOf(this.context),
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        createdAt = createdAt,
    )

private fun NotificationsQuery.OnActivityMentionNotification.toNotification() =
    Notification(
        type =
        NotificationType.Activity(
            User(
                id = this.user?.id ?: 0,
                name = this.user?.name.orEmpty(),
                avatar =
                UserAvatar(
                    this.user?.avatar?.large.orEmpty(),
                    this.user?.avatar?.medium.orEmpty(),
                ),
            ),
        ),
        id = this.id,
        episode = null,
        contexts = listOf(this.context),
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        createdAt = createdAt,
    )

private fun NotificationsQuery.OnActivityReplyNotification.toNotification() =
    Notification(
        type =
        NotificationType.Activity(
            User(
                id = this.user?.id ?: 0,
                name = this.user?.name.orEmpty(),
                avatar =
                UserAvatar(
                    this.user?.avatar?.large.orEmpty(),
                    this.user?.avatar?.medium.orEmpty(),
                ),
            ),
        ),
        id = this.id,
        episode = null,
        contexts = listOf(this.context),
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        createdAt = createdAt,
    )

private fun NotificationsQuery.OnAiringNotification.toNotification() =
    Notification(
        type = NotificationType.Airing,
        id = this.id,
        episode = this.episode,
        contexts = this.contexts,
        media = this.media.convert(),
        createdAt = this.createdAt,
    )

private fun NotificationsQuery.OnFollowingNotification.toNotification() =
    Notification(
        type =
        NotificationType.Following(
            User(
                id = this.user?.id ?: 0,
                name = this.user?.name.orEmpty(),
                avatar =
                UserAvatar(
                    this.user?.avatar?.large.orEmpty(),
                    this.user?.avatar?.medium.orEmpty(),
                ),
            ),
        ),
        id = this.id,
        episode = null,
        contexts = listOf(this.context),
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        createdAt = createdAt,
    )

private fun NotificationsQuery.OnActivityLikeNotification.toNotification() =
    Notification(
        type =
        NotificationType.Activity(
            User(
                id = this.user?.id ?: 0,
                name = this.user?.name.orEmpty(),
                avatar =
                UserAvatar(
                    this.user?.avatar?.large.orEmpty(),
                    this.user?.avatar?.medium.orEmpty(),
                ),
            ),
        ),
        id = this.id,
        episode = null,
        contexts = listOf(this.context),
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        createdAt = createdAt,
    )

private fun NotificationsQuery.OnActivityMessageNotification.toNotification() =
    Notification(
        type =
        NotificationType.Activity(
            User(
                id = this.user?.id ?: 0,
                name = this.user?.name.orEmpty(),
                avatar =
                UserAvatar(
                    this.user?.avatar?.large.orEmpty(),
                    this.user?.avatar?.medium.orEmpty(),
                ),
            ),
        ),
        id = this.id,
        episode = null,
        contexts = listOf(this.context),
        user =
        User(
            id = this.user?.id ?: 0,
            name = this.user?.name.orEmpty(),
            avatar =
            UserAvatar(
                this.user?.avatar?.large.orEmpty(),
                this.user?.avatar?.medium.orEmpty(),
            ),
        ),
        createdAt = createdAt,
    )

private fun NotificationsQuery.Media?.convert(): AniListMedia {
    return AniListMedia(
        idAniList = this?.homeMedia?.id ?: 0,
        idMal = this?.homeMedia?.idMal,
        title = MediaTitle(userPreferred = this?.homeMedia?.title?.userPreferred.orEmpty()),
        type = this?.homeMedia?.type.toDomain(),
        format = this?.homeMedia?.format.toDomain(),
        isFavourite = this?.homeMedia?.isFavourite ?: false,
        nextAiringEpisode = this?.homeMedia?.nextAiringEpisode?.airingAt,
        status = this?.homeMedia?.status.toDomain(),
        startDate =
        if (this?.homeMedia?.startDate?.year != null) {
            FuzzyDate(
                this.homeMedia.startDate.year,
                this.homeMedia.startDate.month,
                this.homeMedia.startDate.day,
            )
        } else {
            null
        },
        coverImage =
        MediaCoverImage(
            this?.homeMedia?.coverImage?.extraLarge.orEmpty(),
            this?.homeMedia?.coverImage?.large.orEmpty(),
            this?.homeMedia?.coverImage?.medium.orEmpty(),
        ),
        bannerImage = this?.homeMedia?.bannerImage.orEmpty(),
        genres = this?.homeMedia?.genres?.mapNotNull { Genre(name = it.orEmpty()) } ?: emptyList(),
        averageScore = this?.homeMedia?.averageScore ?: 0,
        favourites = this?.homeMedia?.favourites ?: 0,
    )
}
