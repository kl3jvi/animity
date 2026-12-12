package com.kl3jvi.animity.bindings

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.text.Html
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.ContentLoadingProgressBar
import androidx.databinding.BindingAdapter
import coil.load
import coil.transform.CircleCropTransformation
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.kl3jvi.animity.data.downloader.DownloadState
import com.bumptech.glide.Glide
import com.kl3jvi.animity.ui.fragments.profile.my.ProfileType
import com.kl3jvi.animity.ui.widgets.EpisodeDownloadView
import io.noties.markwon.Markwon
import java.util.WeakHashMap

/**
 * A binding adapter that loads an image from a url into an ImageView.
 *
 * @param image ImageView - The ImageView that we want to bind the image to.
 * @param url The URL of the image to load.
 */
@BindingAdapter("image")
fun ImageView.provideImageBinding(url: String?) {
    if (!url.isNullOrEmpty()) {
        Glide.with(this)
            .load(url)
            .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
            .into(this)
    }
}

@BindingAdapter("avatarImage")
fun ImageView.setAvatarImage(url: String?) {
    if (!url.isNullOrEmpty()) {
        load(url) {
            crossfade(true)
            transformations(CircleCropTransformation())
        }
    }
}

/**
 * If the value is true, show the view, otherwise hide it.
 *
 * @param view View - The view you want to change the visibility of
 * @param value The value that will be passed to the binding adapter.
 */
@BindingAdapter("android:visibility")
fun View.setVisibility(value: Boolean) {
    isVisible = value
}

@BindingAdapter("htmlText")
fun TextView.setHtml(htmlString: String) {
    text =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Html.fromHtml(htmlString, Html.FROM_HTML_MODE_LEGACY)
        } else {
            Html.fromHtml(htmlString)
        }
}

@BindingAdapter("animatedProgress")
fun ContentLoadingProgressBar.setAnimatedProgress(progress: Int) {
    ObjectAnimator.ofInt(this, "progress", progress)
        .setDuration(400)
        .start()
}

private val markwonByContext = WeakHashMap<Context, Markwon>()

private fun TextView.markwon(): Markwon {
    val appContext = context.applicationContext
    return markwonByContext.getOrPut(appContext) { Markwon.create(appContext) }
}

fun TextView.renderMarkdown(string: String) {
    text = markwon().toMarkdown(string)
}

@BindingAdapter("markdown")
fun TextView.setMarkdownText(string: String) = renderMarkdown(string)

@BindingAdapter("profileTypeVisibility")
fun View.profileBasedVisibility(profileType: ProfileType) {
    isVisible =
        when (profileType) {
            ProfileType.ME -> false
            ProfileType.OTHER -> true
        }
}

@BindingAdapter("dowoladingVisibility")
fun ProgressBar.setDownloadingVisibility(downloadState: DownloadState) {
    when (downloadState) {
        DownloadState.STATE_DOWNLOADING -> {
            isIndeterminate = true
            isVisible = true
        }

        DownloadState.STATE_COMPLETED -> {
            progress = 100
            isVisible = true
        }

        DownloadState.STATE_NOT_DOWNLOADED -> isVisible = false
        else -> isVisible = false
    }
}

fun View.visible() {
    visibility = View.VISIBLE
}

fun View.gone() {
    visibility = View.GONE
}

@BindingAdapter("tintImageBasedOnTime")
fun ImageView.tintImageBasedOnTime(hour: String) {
//    val color = when (hour) {
//        "In 0 hours" -> Color.parseColor("#FFC107")
//        "In 1 hours" -> Color.parseColor("#FF9800")
//        "In 2 hours" -> Color.parseColor("#FF5722")
//
//        else -> Color.parseColor("#FF5722")
//    }
    val color =
        when {
            hour.startsWith("In 0 hours") -> Color.parseColor("#FFC107") // Yellow color for airing now
            hour.startsWith("In 1 hours") -> Color.parseColor("#ADFF2F") // Greenish color for airing in 1 hour
            hour.startsWith("In 2 hours") -> Color.parseColor("#7CFC00") // Different greenish color for airing in 2 hours
            hour.startsWith("In") -> Color.parseColor("#32CD32") // Green color for other upcoming animes
            else -> Color.parseColor("#FFC107") // Red color for aired animes
        }
    setColorFilter(color)
    setColorFilter(color)
}

@BindingAdapter("state")
fun EpisodeDownloadView.downloadState(downloadState: DownloadState) {
    setDownloadState(downloadState)
}
