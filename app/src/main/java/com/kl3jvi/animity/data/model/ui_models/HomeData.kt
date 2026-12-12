package com.kl3jvi.animity.data.model.ui_models

import android.content.res.Resources
import android.os.Parcelable
import androidx.annotation.StringRes
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kl3jvi.animity.domain.model.AniListMedia
import kotlinx.parcelize.Parcelize

data class HomeData(
    val updateInfo: VersionInfo? = null,
    /** Hero carousel: picks for the viewer, topped up with this season's most popular. */
    val hero: List<AniListMedia> = emptyList(),
    val topTen: List<AniListMedia> = emptyList(),
    val rows: List<HomeRow> = emptyList(),
    val review: List<Review> = emptyList(),
    /** The viewer's most-watched genres, most first; each gets its own row once loaded. */
    val favouriteGenres: List<String> = emptyList(),
) {
    /** Every anime on the page, once each. */
    val allMedia: List<AniListMedia>
        get() = (hero + topTen + rows.flatMap(HomeRow::items)).distinctBy(AniListMedia::idAniList)
}

/** One home carousel. [titleArg] fills the placeholder in [title], such as a genre name. */
data class HomeRow(
    val key: String,
    @StringRes val title: Int,
    val items: List<AniListMedia>,
    val titleArg: String? = null,
) {
    fun title(resources: Resources): String =
        titleArg?.let { resources.getString(title, it) } ?: resources.getString(title)
}

fun AniListMedia.mapToEntity(): AniListMediaEntity {
    return AniListMediaEntity(idAniList, title.userPreferred, coverImage.extraLarge)
}

@Entity(tableName = "schedule_table")
@Parcelize
data class AniListMediaEntity(
    @PrimaryKey
    val idAniList: Int,
    val title: String,
    val coverImage: String,
) : Parcelable
