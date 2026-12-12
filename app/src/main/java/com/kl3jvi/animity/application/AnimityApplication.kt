package com.kl3jvi.animity.application

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.hilt.work.HiltWorkerFactory
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadService
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.secrets.LibraryInitializer
import com.kl3jvi.animity.workers.AnimesDownloadService
import com.kl3jvi.animity.workers.NotificationWorker
import com.onesignal.OneSignal
import com.onesignal.debug.LogLevel
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class AnimityApplication : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override fun onCreate() {
        FirebaseApp.initializeApp(this)
        super.onCreate()
        initExternalLibs()
        initOneSignal()
        createNotificationChannel()
        setupNotificationWorker()
        resumeDownloads()
        disableNightMode()
    }

    @OptIn(UnstableApi::class)
    private fun resumeDownloads() {
        try {
            // The manager stays paused until this service starts, including after the process dies.
            DownloadService.start(this, AnimesDownloadService::class.java)
        } catch (_: IllegalStateException) {
            // The process was started in the background. The next in-app download action resumes the queue.
        }
    }

    private fun disableNightMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
    }

    private fun initExternalLibs() {
        LibraryInitializer.initialize()
    }

    private fun initOneSignal() {
        OneSignal.Debug.logLevel = LogLevel.VERBOSE
        OneSignal.initWithContext(this, "f8d936f4-2d9f-4c53-9f85-e2d3789d9174")
    }

    private fun setupNotificationWorker() {
        if (!hasNotificationPermissions()) {
            return
        }

        val workInfos =
            WorkManager.getInstance(this)
                .getWorkInfosByTag(TAG_PERIODIC_WORK_REQUEST)
        val hasExistingWorkRequest = workInfos.get().isNotEmpty()

        if (!hasExistingWorkRequest) {
            val work =
                createPeriodicWorkerRequest(
                    Frequency(
                        repeatInterval = 10,
                        repeatIntervalTimeUnit = TimeUnit.MINUTES,
                    ),
                )

            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                TAG_PERIODIC_WORK_REQUEST,
                ExistingPeriodicWorkPolicy.KEEP,
                work,
            )
        }
    }

    private fun hasNotificationPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            true
        } else {
            ContextCompat.checkSelfPermission(
                this,
                POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun createPeriodicWorkerRequest(frequency: Frequency): PeriodicWorkRequest {
        val constraints = getWorkerConstrains()

        return PeriodicWorkRequestBuilder<NotificationWorker>(
            frequency.repeatInterval,
            frequency.repeatIntervalTimeUnit,
        ).apply {
            setConstraints(constraints)
            addTag(TAG_PERIODIC_WORK_REQUEST)
        }.build()
    }

    private fun getWorkerConstrains() =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(false)
            .build()

    private fun createNotificationChannel() {
        // Create the NotificationChannel, but only on API 26+ because
        // the NotificationChannel class is new and not in the support library
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.channel_name)
            val descriptionText = getString(R.string.channel_description)
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel =
                NotificationChannel(ANIMITY_NOTIFICATIONS_CHANNEL_ID, name, importance).apply {
                    description = descriptionText
                }
            // Register the channel with the system
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override val workManagerConfiguration: Configuration
        get() =
            Configuration.Builder()
                .setWorkerFactory(workerFactory)
                .setInitializationExceptionHandler(
                    Consumer { throwable ->
                        Log.e("WorkManager", "Initialization error: ", throwable)
                    },
                )
                .setMinimumLoggingLevel(Log.INFO)
                .build()

    companion object {
        const val ANIMITY_NOTIFICATIONS_CHANNEL_ID = "ANIMITY_NOTIFICATIONS_CHANNEL_ID"
        const val TAG_PERIODIC_WORK_REQUEST = "periodic_work_request"
    }
}
