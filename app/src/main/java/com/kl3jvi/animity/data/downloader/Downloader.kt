package com.kl3jvi.animity.data.downloader

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.kl3jvi.animity.domain.model.PlaybackSource
import com.kl3jvi.animity.utils.logError
import com.kl3jvi.animity.workers.AnimesDownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

enum class DownloadState(val count: Int) {
    STATE_QUEUED(0),
    STATE_STOPPED(1),
    STATE_DOWNLOADING(2),
    STATE_COMPLETED(3),
    STATE_FAILED(4),
    STATE_REMOVING(5),
    STATE_RESTARTING(7),
    STATE_NOT_DOWNLOADED(-1),
    STATE_RESOLVING(-2),
    STATE_WAITING(-3),
    ;

    companion object {
        fun getNameFromCount(count: Int): DownloadState =
            entries.firstOrNull { it.count == count } ?: STATE_NOT_DOWNLOADED
    }
}

internal data class DownloadRequestData(val title: String, val headers: Map<String, String>)

@OptIn(UnstableApi::class)
internal fun DownloadRequest.metadata(): DownloadRequestData? = try {
    Gson().fromJson(data.decodeToString(), DownloadRequestData::class.java)
} catch (_: JsonParseException) {
    null
}

@OptIn(UnstableApi::class)
class Downloader @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val downloadManager: DownloadManager,
    ioDispatcher: CoroutineDispatcher,
) {
    internal data class Snapshot(val downloads: List<Download>, val waiting: Boolean, val initialized: Boolean)

    internal val snapshots = flow {
        while (true) {
            try {
                emit(snapshot())
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                logError(e)
            }
            delay(750)
        }
    }.flowOn(ioDispatcher)

    internal suspend fun snapshot(): Snapshot {
        val indexed = downloadManager.downloadIndex.getDownloads().use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val download = cursor.download
                    put(download.request.id, download)
                }
            }
        }
        // The current downloads carry live byte counts between index updates.
        return withContext(Dispatchers.Main.immediate) {
            val current = downloadManager.currentDownloads.associateBy { it.request.id }
            Snapshot((indexed + current).values.toList(), downloadManager.isWaitingForRequirements, downloadManager.isInitialized)
        }
    }

    internal fun enqueue(id: String, title: String, source: PlaybackSource) {
        val uri = Uri.parse(source.url)
        val mimeType = when (uri.lastPathSegment?.substringAfterLast('.')?.lowercase()) {
            "m3u8" -> "application/x-mpegURL"
            "mpd" -> "application/dash+xml"
            else -> null
        }
        val request = DownloadRequest.Builder(id, uri)
            .setMimeType(mimeType)
            .setData(Gson().toJson(DownloadRequestData(title, source.headers)).encodeToByteArray())
            .build()
        enqueue(request)
    }

    internal fun enqueue(request: DownloadRequest) {
        DownloadService.sendAddDownload(appContext, AnimesDownloadService::class.java, request, true)
    }

    internal fun setPaused(id: String, paused: Boolean) {
        DownloadService.sendSetStopReason(
            appContext,
            AnimesDownloadService::class.java,
            id,
            if (paused) PAUSED else Download.STOP_REASON_NONE,
            true,
        )
    }

    internal fun remove(id: String) {
        DownloadService.sendRemoveDownload(appContext, AnimesDownloadService::class.java, id, true)
    }

    private companion object {
        // Any non-zero stop reason keeps Media3 from resuming this download on its own.
        const val PAUSED = 1
    }
}
