package com.kl3jvi.animity.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.apollographql.apollo.exception.ApolloException
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import com.kl3jvi.animity.domain.repositories.ListSyncRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Tells AniList the viewer finished an episode. Runs once the device is online, so episodes
 * watched offline (downloads) sync later, and retries with backoff when AniList is unreachable.
 */
@HiltWorker
class WatchProgressWorker
@AssistedInject
constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val listSync: ListSyncRepository,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val mediaId = inputData.getInt(KEY_MEDIA_ID, 0)
        val episode = inputData.getInt(KEY_EPISODE, 0)
        if (mediaId <= 0 || episode <= 0) return Result.failure()
        return try {
            val entry = listSync.recordWatched(mediaId, episode)
            Result.success(
                workDataOf(KEY_UPDATED to (entry != null), KEY_STATUS to entry?.status?.name),
            )
        } catch (e: ApolloNetworkException) {
            Result.retry()
        } catch (e: ApolloHttpException) {
            val temporary = e.statusCode == HTTP_TOO_MANY_REQUESTS || e.statusCode >= HTTP_SERVER_ERROR
            if (temporary) Result.retry() else Result.failure()
        } catch (e: ApolloException) {
            // GraphQL errors such as an expired login: retrying would not help.
            Result.failure()
        }
    }

    companion object {
        const val KEY_UPDATED = "updated"
        const val KEY_STATUS = "status"
        private const val KEY_MEDIA_ID = "media_id"
        private const val KEY_EPISODE = "episode"
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_SERVER_ERROR = 500

        /**
         * Queues the sync and returns the request id. Work for one anime runs in order, so an
         * episode queued while offline is never lost behind a later one.
         */
        fun enqueue(
            context: Context,
            mediaId: Int,
            episode: Int,
        ): UUID {
            val request =
                OneTimeWorkRequestBuilder<WatchProgressWorker>()
                    .setInputData(workDataOf(KEY_MEDIA_ID to mediaId, KEY_EPISODE to episode))
                    .setConstraints(
                        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    uniqueName(mediaId),
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    request,
                )
            return request.id
        }

        /** Name of the work chain for [mediaId]; observe it to see when AniList was updated. */
        fun uniqueName(mediaId: Int) = "anilist-progress-$mediaId"
    }
}
