package com.kl3jvi.animity.utils

import android.content.Context
import android.util.DisplayMetrics
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment

fun Context.getPreferenceKey(
    @StringRes resourceId: Int,
): String = resources.getString(resourceId)

fun Fragment.calculateNoOfColumns(columnWidthDp: Float): Int {
    val displayMetrics: DisplayMetrics = resources.displayMetrics
    val screenWidthDp = displayMetrics.widthPixels / displayMetrics.density
    return (screenWidthDp / columnWidthDp + 0.5).toInt()
}
