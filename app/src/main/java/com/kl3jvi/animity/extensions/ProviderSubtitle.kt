package com.kl3jvi.animity.extensions

import com.kl3jvi.animity.domain.model.PlaybackSubtitle
import com.kl3jvi.animity.domain.model.SubtitleFormat
import okhttp3.HttpUrl

internal fun providerSubtitle(
    baseUrl: HttpUrl,
    file: String?,
    label: String?,
    language: String? = null,
    formatHint: String? = null,
    isDefault: Boolean = false,
    isForced: Boolean = false,
): PlaybackSubtitle? {
    val url = file?.trim()?.takeIf(String::isNotEmpty)?.let(baseUrl::resolve) ?: return null
    val format = when (formatHint?.lowercase() ?: url.encodedPath.substringAfterLast('.').lowercase()) {
        "ass", "ssa", "text/x-ssa" -> SubtitleFormat.ASS
        "srt", "application/x-subrip" -> SubtitleFormat.SRT
        "vtt", "webvtt", "text/vtt" -> SubtitleFormat.VTT
        else -> return null
    }
    return PlaybackSubtitle(
        url.toString(),
        label?.takeIf(String::isNotBlank) ?: language?.takeIf(String::isNotBlank) ?: url.pathSegments.last(),
        format,
        language?.takeIf(String::isNotBlank),
        isDefault,
        isForced,
    )
}
