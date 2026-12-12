package com.kl3jvi.animity.data.mapper

import com.apollographql.apollo.api.Optional
import com.kl3jvi.animity.domain.model.FuzzyDate
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.domain.model.MediaStatusAnimity
import com.kl3jvi.animity.fragment.ListEntry as ListEntryFragment
import com.kl3jvi.animity.type.FuzzyDateInput
import com.kl3jvi.animity.type.MediaListStatus

fun MediaStatusAnimity.toGraphQl(): MediaListStatus =
    when (this) {
        MediaStatusAnimity.COMPLETED -> MediaListStatus.COMPLETED
        MediaStatusAnimity.WATCHING -> MediaListStatus.CURRENT
        MediaStatusAnimity.DROPPED -> MediaListStatus.DROPPED
        MediaStatusAnimity.PAUSED -> MediaListStatus.PAUSED
        MediaStatusAnimity.PLANNING -> MediaListStatus.PLANNING
        MediaStatusAnimity.REPEATING -> MediaListStatus.REPEATING
        MediaStatusAnimity.NOTHING -> MediaListStatus.UNKNOWN__
    }

fun FuzzyDate.toInput() =
    FuzzyDateInput(Optional.present(year), Optional.present(month), Optional.present(day))

fun ListEntryFragment.toDomain() =
    ListEntry(
        id = id,
        status = MediaStatusAnimity.stringToMediaListStatus(status?.rawValue),
        progress = progress ?: 0,
        score = score?.toInt() ?: 0,
        repeat = repeat ?: 0,
        startedAt = startedAt?.run { fuzzyDateOrNull(year, month, day) },
        completedAt = completedAt?.run { fuzzyDateOrNull(year, month, day) },
    )

// AniList sends an empty date as all-null fields.
private fun fuzzyDateOrNull(
    year: Int?,
    month: Int?,
    day: Int?,
) = if (year == null) null else FuzzyDate(year, month, day)
