package com.kl3jvi.animity.workers

import android.app.Notification
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.downloader.metadata
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class AnimesDownloadService : DownloadService(91, 1000, CHANNEL_ID, R.string.title_downloads, 0) {
    @Inject
    lateinit var downloadManagerDependency: DownloadManager

    override fun getDownloadManager(): DownloadManager = downloadManagerDependency

    override fun getScheduler() = PlatformScheduler(this, 92)

    override fun getForegroundNotification(downloads: MutableList<Download>, notMetRequirements: Int): Notification =
        DownloadNotificationHelper(this, CHANNEL_ID).buildProgressNotification(
            this,
            R.drawable.ic_notification_icon,
            null,
            downloads.singleOrNull()?.request?.metadata()?.title,
            downloads,
            notMetRequirements,
        )

    companion object {
        private const val CHANNEL_ID = "anime_downloads"
    }
}
