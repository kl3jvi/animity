package com.kl3jvi.animity.utils

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/** Grows this view's top padding by the status bar height, for screens drawn edge to edge. */
fun View.padTopForStatusBar() {
    val baseTop = paddingTop
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        v.updatePadding(top = baseTop + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
        insets
    }
}

/** Grows this view's bottom padding by the navigation bar height, for screens drawn edge to edge. */
fun View.padBottomForNavBar() {
    val baseBottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        v.updatePadding(bottom = baseBottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom)
        insets
    }
}

/** Draws the activity behind transparent status and navigation bars. */
fun Activity.drawEdgeToEdge() {
    // Theme.Animity.NoActionBar asks for a translucent status bar, which paints a scrim over the art.
    window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT
}
