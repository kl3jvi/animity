package com.kl3jvi.animity.ui.activities.login

import androidx.lifecycle.ViewModel
import com.kl3jvi.animity.domain.repositories.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class LoginViewModel
@Inject
constructor(
    private val userRepository: UserRepository,
) : ViewModel() {
    /** True once [hasValidSession] found the stored token past its expiry and cleared it. */
    var sessionExpired = false
        private set

    /** A stored token that hasn't expired. An expired one is cleared, and [sessionExpired] set. */
    fun hasValidSession(): Boolean {
        if (userRepository.bearerToken.isNullOrEmpty()) return false
        val expiresAt = userRepository.expiration ?: NO_EXPIRY
        if (expiresAt != NO_EXPIRY && expiresAt <= nowSeconds()) {
            userRepository.clearSession()
            sessionExpired = true
            return false
        }
        return true
    }

    fun saveSession(
        token: String,
        expiresInSeconds: Int?,
    ) = with(userRepository) {
        setBearerToken(token)
        setExpirationTime(expiresInSeconds?.let { nowSeconds() + it } ?: NO_EXPIRY)
    }

    private fun nowSeconds() = (System.currentTimeMillis() / 1000).toInt()

    private companion object {
        const val NO_EXPIRY = -1 // what storage returns when no expiry was saved
    }
}
