package com.kl3jvi.animity.analytics

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import kotlinx.coroutines.launch

/**
 * Logs a screen view once this screen is in the foreground: Firebase drops screen views sent
 * while the app is in the background, which includes everything logged from onCreate.
 */
fun LifecycleOwner.logScreen(
    analytics: Analytics,
    name: String,
    screenClass: String,
) {
    lifecycleScope.launch { withResumed { analytics.screen(name, screenClass) } }
}
