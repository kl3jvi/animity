package com.kl3jvi.animity.data.network.interceptor

import android.content.Context
import android.content.Intent
import android.util.Log
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.ui.activities.login.LoginActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Signs AniList requests with the stored token. AniList tokens can't be refreshed, so when AniList
 * rejects one the session is over: it is cleared and the user is sent back to sign in.
 */
class HeaderInterceptor @Inject constructor(
    private val localStorage: PersistenceRepository,
    @ApplicationContext private val context: Context,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        val token =
            localStorage.bearerToken ?: run {
                Log.d("HeaderInterceptor", "No bearer token found. Proceeding without it.")
                return chain.proceed(originalRequest)
            }

        val newRequest =
            originalRequest.newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .build()

        return chain.proceed(newRequest).also { response ->
            if (response.rejectsToken()) endSession(token)
        }
    }

    // AniList answers an expired or revoked token with 401, or with 400 "Invalid token".
    private fun Response.rejectsToken() =
        code == 401 || (code == 400 && peekBody(ERROR_PEEK_BYTES).string().contains("Invalid token", ignoreCase = true))

    @Synchronized
    private fun endSession(rejectedToken: String) {
        // Parallel requests can all fail with the same token; only the first one ends the session.
        if (localStorage.bearerToken != rejectedToken) return
        Log.w("HeaderInterceptor", "AniList rejected the token. Signing out.")
        localStorage.clearSession()
        context.startActivity(
            Intent(context, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(LoginActivity.EXTRA_SESSION_EXPIRED, true),
        )
    }

    private companion object {
        const val ERROR_PEEK_BYTES = 1024L
    }
}
