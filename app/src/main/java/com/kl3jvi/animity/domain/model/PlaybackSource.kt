package com.kl3jvi.animity.domain.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

data class PlaybackSource(
    val label: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<PlaybackSubtitle> = emptyList(),
    val edition: PlaybackEdition? = null,
    val provider: String? = null,
)

data class PlaybackSubtitle(
    val url: String,
    val label: String,
    val format: SubtitleFormat,
    val language: String? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
)

enum class SubtitleFormat { ASS, SRT, VTT }

enum class PlaybackEdition { SUB, DUB, RAW }

@Parcelize
data class EpisodeLookup(
    val animeId: Int,
    val titles: List<String>,
    val year: Int?,
    val episodeNumber: String,
) : Parcelable
