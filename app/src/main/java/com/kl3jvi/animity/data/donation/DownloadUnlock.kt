package com.kl3jvi.animity.data.donation

import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.kl3jvi.animity.BuildConfig
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.utils.logError
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.tasks.await

sealed interface UnlockStatus {
    data object Unlocked : UnlockStatus

    /** Not unlocked yet; a donation with [code] in its message unlocks this AniList account. */
    data class Locked(val code: String) : UnlockStatus

    data object LoginRequired : UnlockStatus

    data object Error : UnlockStatus
}

/**
 * Downloads switch on after a one time Ko-fi donation of more than 1 USD.
 *
 * `downloadStatus` (firebase/functions) checks the AniList token with AniList and hands that
 * account a short code. The donor pastes it into the Ko-fi message; Ko-fi's webhook carries it to
 * the server, which unlocks the account. The unlock follows the AniList account to any phone.
 */
@Singleton
class DownloadUnlock
@Inject
constructor(
    private val preferences: SharedPreferences,
    private val storage: PersistenceRepository,
) {
    val isUnlocked: Boolean get() = preferences.getBoolean(KEY_UNLOCKED, false)

    suspend fun status(): UnlockStatus {
        val token = storage.bearerToken ?: return UnlockStatus.LoginRequired
        return try {
            val data = functions
                .getHttpsCallable(STATUS_FUNCTION)
                .call(mapOf("token" to token))
                .await()
                .getData() as? Map<*, *>
            val code = data?.get("code") as? String
            when {
                data?.get("unlocked") == true -> {
                    preferences.edit { putBoolean(KEY_UNLOCKED, true) }
                    UnlockStatus.Unlocked
                }
                code != null -> UnlockStatus.Locked(code)
                else -> UnlockStatus.Error
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            if (e.code == FirebaseFunctionsException.Code.UNAUTHENTICATED) {
                UnlockStatus.LoginRequired
            } else {
                logError(e)
                UnlockStatus.Error
            }
        } catch (e: Exception) {
            logError(e)
            UnlockStatus.Error
        }
    }

    private val functions by lazy {
        FirebaseFunctions.getInstance().apply {
            if (BuildConfig.FUNCTIONS_EMULATOR_HOST.isNotEmpty()) {
                useEmulator(BuildConfig.FUNCTIONS_EMULATOR_HOST, FUNCTIONS_EMULATOR_PORT)
            }
        }
    }

    private companion object {
        const val FUNCTIONS_EMULATOR_PORT = 5001
        const val KEY_UNLOCKED = "downloadsUnlocked"
        const val STATUS_FUNCTION = "downloadStatus"
    }
}
