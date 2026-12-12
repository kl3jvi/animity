package com.kl3jvi.animity.ui.activities.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.kl3jvi.animity.domain.model.PlaybackSubtitle
import com.kl3jvi.animity.domain.model.SubtitleFormat

private const val SUBTITLE_TRACK_PREFIX = "provider-subtitle-"

@OptIn(UnstableApi::class)
internal fun PlaybackSubtitle.media3Configuration(index: Int): MediaItem.SubtitleConfiguration =
    MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
        .setId("$SUBTITLE_TRACK_PREFIX$index")
        .setLabel(label)
        .setLanguage(language)
        .setMimeType(
            when (format) {
                SubtitleFormat.ASS -> MimeTypes.TEXT_VTT
                SubtitleFormat.SRT -> MimeTypes.APPLICATION_SUBRIP
                SubtitleFormat.VTT -> MimeTypes.TEXT_VTT
            },
        )
        .setSelectionFlags(
            (if (isDefault) C.SELECTION_FLAG_DEFAULT else 0) or (if (isForced) C.SELECTION_FLAG_FORCED else 0),
        )
        .build()

internal fun Tracks.supports(type: Int): Boolean =
    groups.any { it.type == type && it.isSupported }

internal fun Player.selectedSubtitleIndex(): Int? =
    currentTracks.selectedFormat(C.TRACK_TYPE_TEXT)
        ?.id?.takeIf { it.startsWith(SUBTITLE_TRACK_PREFIX) }
        ?.removePrefix(SUBTITLE_TRACK_PREFIX)?.toIntOrNull()

internal fun Player.selectedAudioLanguage(): String? {
    val audioLanguages = currentTracks.groups.asSequence().filter { it.type == C.TRACK_TYPE_AUDIO }
        .flatMap { group -> (0 until group.length).asSequence().mapNotNull { group.getTrackFormat(it).language } }
        .distinct().take(2).count()
    return currentTracks.selectedFormat(C.TRACK_TYPE_AUDIO)?.language?.takeIf { audioLanguages > 1 }
}

internal fun Player.selectProviderSubtitle(index: Int?) {
    val parameters = trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, index == null)
    if (index != null) {
        val id = "$SUBTITLE_TRACK_PREFIX$index"
        val group = currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.getTrackFormat(0).id == id }
            ?: return
        parameters.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
    }
    trackSelectionParameters = parameters.build()
}

internal fun Tracks.selectedFormat(type: Int) = groups.asSequence()
    .filter { it.type == type && it.isSelected }
    .mapNotNull { group -> (0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat) }
    .firstOrNull()
