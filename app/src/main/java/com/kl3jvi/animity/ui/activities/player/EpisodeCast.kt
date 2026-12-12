package com.kl3jvi.animity.ui.activities.player

import android.util.Log
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.MediaError
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.kl3jvi.animity.domain.model.PlaybackSource
import com.kl3jvi.animity.domain.model.PlaybackSubtitle
import io.animity.anime_player.cast.AnimityCastThemeFactory
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
internal class EpisodeCast(
    private val button: MediaRouteButton,
    private val localPlayer: Player,
    private val source: PlaybackSource,
    private val scope: CoroutineScope,
    private val seekBackMs: Long,
    private val seekForwardMs: Long,
    private val onPlayerChanged: (Player) -> Unit,
    private val onFinished: () -> Unit,
    private val onError: () -> Unit,
) : SessionAvailabilityListener {
    private val converter = DefaultMediaItemConverter()
    private var context: CastContext? = null
    private var castPlayer: CastPlayer? = null
    private var playback: RemotePlayback? = null
    private var preparing: Job? = null
    private var released = false

    val isCasting: Boolean get() = playback != null || preparing?.isActive == true
    val hasCurrentMedia: Boolean get() = playback?.hasCurrentMedia ?: true
    val subtitleChoices: List<PlaybackSubtitle>
        get() = if (playback?.relay == null) emptyList() else source.subtitles
    val subtitleIndex: Int? get() = playback?.client?.mediaStatus?.activeTrackIds
        ?.firstOrNull(::isProviderSubtitleId)?.let { (it - FIRST_SUBTITLE_ID).toInt() }

    fun selectSubtitle(index: Int?) {
        val remote = playback?.takeIf { it.hasCurrentMedia } ?: return
        if (index != null && subtitleChoices.getOrNull(index) == null) return
        val activeIds = (remote.client.mediaStatus?.activeTrackIds ?: longArrayOf())
            .filterNot(::isProviderSubtitleId)
        val tracks = if (index == null) activeIds else activeIds + (FIRST_SUBTITLE_ID + index)
        remote.client.setActiveMediaTracks(tracks.toLongArray()).setResultCallback { result ->
            if (result.status.isSuccess && playback === remote) localPlayer.selectProviderSubtitle(index)
        }
    }

    fun initialize() {
        CastContext.getSharedInstance(button.context.applicationContext, Dispatchers.IO.asExecutor())
            .addOnSuccessListener { castContext ->
                if (released) return@addOnSuccessListener
                context = castContext
                CastButtonFactory.setUpMediaRouteButton(button.context.applicationContext, button)
                button.dialogFactory = AnimityCastThemeFactory()
                button.visibility = View.VISIBLE
                castPlayer = CastPlayer(castContext, converter, seekBackMs, seekForwardMs).also {
                    it.setSessionAvailabilityListener(this)
                }
                castCurrentMedia()
            }
            .addOnFailureListener { Log.w("EpisodeCast", "Could not initialize Google Cast", it) }
    }

    override fun onCastSessionAvailable() = castCurrentMedia()

    override fun onCastSessionUnavailable() {
        preparing?.cancel()
        returnToPhone()
    }

    private fun castCurrentMedia() {
        val player = castPlayer?.takeIf { it.isCastSessionAvailable } ?: return
        val session = context?.sessionManager?.currentCastSession ?: return
        val client = session.remoteMediaClient ?: return
        val item = localPlayer.currentMediaItem ?: return
        val mimeType = castMimeType(source.url) ?: return
        if (isCasting) return

        val isHls = mimeType == MimeTypes.APPLICATION_M3U8
        val audioLanguage = localPlayer.selectedAudioLanguage().takeIf { isHls }
        val needsRelay = source.subtitles.isNotEmpty() || (isHls && (source.headers.isNotEmpty() || audioLanguage != null))
        if (!needsRelay) {
            loadRemoteMedia(player, client, item, source.url, mimeType, null)
            return
        }

        preparing = scope.launch {
            var relay: CastHlsRelay? = null
            try {
                val receiver = session.castDevice?.inetAddress ?: throw IOException("Missing Cast device address")
                val sourceUrl = source.url.toHttpUrlOrNull() ?: return@launch
                withContext(Dispatchers.IO) {
                    relay = CastHlsRelay.startForReceiver(receiver, sourceUrl, source.headers, relayHttpClient, audioLanguage)
                }
                if (!player.isCastSessionAvailable || session.remoteMediaClient !== client) return@launch
                val activeRelay = checkNotNull(relay)
                loadRemoteMedia(player, client, item, if (isHls) activeRelay.url else source.url, mimeType, activeRelay)
                relay = null
            } catch (error: IOException) {
                Log.w("EpisodeCast", "Could not start the HLS relay", error)
                context?.sessionManager?.endCurrentSession(true)
                onError()
            } finally {
                relay?.stop()
            }
        }
    }

    private fun loadRemoteMedia(
        player: CastPlayer,
        client: RemoteMediaClient,
        item: MediaItem,
        url: String,
        mimeType: String,
        relay: CastHlsRelay?,
    ) {
        val media = item.buildUpon().setUri(url).setMimeType(mimeType).build()
        val remote = RemotePlayback(client, url, localPlayer.currentPosition, localPlayer.playWhenReady, relay)
        localPlayer.pause()
        playback = remote
        onPlayerChanged(player)
        client.registerCallback(remote)
        client.addProgressListener(remote, 1_000)
        if (remote.hasCurrentMedia && (client.isPlaying || client.isPaused || client.isBuffering)) {
            remote.onStatusUpdated()
            return
        }

        val baseItem = converter.toMediaQueueItem(media)
        val subtitleTracks = relay?.let(::castSubtitleTracks).orEmpty()
        val queueItem = if (subtitleTracks.isEmpty()) {
            MediaQueueItem.Builder(baseItem)
        } else {
            val baseInfo = checkNotNull(baseItem.media)
            val info = MediaInfo.Builder(baseInfo.contentId)
                .setContentUrl(url)
                .setContentType(baseInfo.contentType)
                .setStreamType(baseInfo.streamType)
                .setMetadata(baseInfo.metadata)
                .setCustomData(baseInfo.customData)
                .setMediaTracks(subtitleTracks)
                .setTextTrackStyle(castCaptionStyle(button.context))
                .build()
            val selectedIndex = localPlayer.selectedSubtitleIndex()
                ?: if (localPlayer.currentTracks.isEmpty &&
                    C.TRACK_TYPE_TEXT !in localPlayer.trackSelectionParameters.disabledTrackTypes
                ) source.subtitles.indexOfFirst { it.isDefault }.takeIf { it >= 0 } else null
            MediaQueueItem.Builder(info).setActiveTrackIds(
                if (selectedIndex == null) longArrayOf() else longArrayOf(FIRST_SUBTITLE_ID + selectedIndex),
            )
        }.setAutoplay(remote.playWhenReady).build()
        client.queueLoad(arrayOf(queueItem), 0, MediaStatus.REPEAT_MODE_REPEAT_OFF, remote.position, null)
            .setResultCallback { result ->
                if (!result.status.isSuccess) {
                    Log.w("EpisodeCast", "Cast load failed with status ${result.status.statusCode}")
                    castFailed(remote)
                }
            }
    }

    private fun castSubtitleTracks(relay: CastHlsRelay): List<MediaTrack> =
        source.subtitles.mapIndexedNotNull { index, subtitle ->
            val url = relay.subtitleUrl(subtitle) ?: return@mapIndexedNotNull null
            MediaTrack.Builder(FIRST_SUBTITLE_ID + index, MediaTrack.TYPE_TEXT)
                .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                .setName(subtitle.label)
                .setLanguage(subtitle.language ?: "und")
                .setContentType(MimeTypes.TEXT_VTT)
                .setContentId(url)
                .build()
        }

    private fun isProviderSubtitleId(id: Long): Boolean =
        id >= FIRST_SUBTITLE_ID && id - FIRST_SUBTITLE_ID < source.subtitles.size

    private fun castFailed(remote: RemotePlayback) {
        if (playback !== remote) return
        returnToPhone()
        context?.sessionManager?.endCurrentSession(true)
        onError()
    }

    private fun returnToPhone() {
        val remote = detachPlayback() ?: return
        localPlayer.seekTo(remote.position)
        localPlayer.playWhenReady = remote.playWhenReady
        onPlayerChanged(localPlayer)
    }

    private fun detachPlayback(): RemotePlayback? {
        val remote = playback ?: return null
        playback = null
        remote.client.unregisterCallback(remote)
        remote.client.removeProgressListener(remote)
        remote.relay?.stop()
        return remote
    }

    fun release() {
        released = true
        preparing?.cancel()
        detachPlayback()
        castPlayer?.setSessionAvailabilityListener(null)
        castPlayer?.release()
        castPlayer = null
    }

    private inner class RemotePlayback(
        val client: RemoteMediaClient,
        private val url: String,
        var position: Long,
        var playWhenReady: Boolean,
        val relay: CastHlsRelay?,
    ) : RemoteMediaClient.Callback(), RemoteMediaClient.ProgressListener {
        val hasCurrentMedia: Boolean get() = client.mediaInfo?.contentUrl == url

        override fun onProgressUpdated(progressMs: Long, durationMs: Long) {
            if (hasCurrentMedia && progressMs >= 0) position = progressMs
        }

        override fun onStatusUpdated() {
            if (!hasCurrentMedia) return
            when {
                client.isPlaying -> playWhenReady = true
                client.isPaused -> playWhenReady = false
                client.idleReason == MediaStatus.IDLE_REASON_FINISHED -> {
                    if (client.streamDuration > 0) position = client.streamDuration
                    playWhenReady = false
                    onFinished()
                    return
                }
                client.idleReason == MediaStatus.IDLE_REASON_ERROR -> {
                    castFailed(this)
                    return
                }
            }
            onProgressUpdated(client.approximateStreamPosition, client.streamDuration)
        }

        override fun onMediaError(error: MediaError) {
            Log.w("EpisodeCast", "Cast media error ${error.detailedErrorCode} (${error.reason})")
            castFailed(this)
        }
    }

    companion object {
        private const val FIRST_SUBTITLE_ID = 10_000L
        private val relayHttpClient = OkHttpClient()
    }
}

internal fun castMimeType(url: String): String? {
    val path = url.toHttpUrlOrNull()?.encodedPath?.lowercase() ?: return null
    return when {
        path.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
        path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        path.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
        else -> MimeTypes.VIDEO_MP4
    }
}
