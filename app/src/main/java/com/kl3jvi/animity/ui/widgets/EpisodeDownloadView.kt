package com.kl3jvi.animity.ui.widgets

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.downloader.DownloadState

class EpisodeDownloadView
@JvmOverloads
constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    private val downloadButton: ImageButton
    private val progressBar: ProgressBar
    private val stateImageView: ImageView

    init {
        progressBar =
            ProgressBar(context).apply {
                layoutParams = LayoutParams(48.dp, 48.dp, Gravity.CENTER)
                isIndeterminate = true
                visibility = GONE
            }

        downloadButton =
            ImageButton(context).apply {
                layoutParams = LayoutParams(48.dp, 48.dp, Gravity.CENTER)
                setBackgroundResource(android.R.color.transparent)
                setImageResource(R.drawable.ic_download_filled)
                visibility = GONE
            }

        stateImageView =
            ImageView(context).apply {
                layoutParams = LayoutParams(48.dp, 48.dp, Gravity.CENTER)
                visibility = GONE
            }

        addView(progressBar)
        addView(downloadButton)
        addView(stateImageView)
    }

    fun setDownloadState(downloadState: DownloadState) {
        // Hide all views
        downloadButton.visibility = GONE
        progressBar.visibility = GONE
        stateImageView.visibility = GONE

        // Show the view corresponding to the current state
        when (downloadState) {
            DownloadState.STATE_NOT_DOWNLOADED, DownloadState.STATE_FAILED, DownloadState.STATE_STOPPED, DownloadState.STATE_REMOVING, DownloadState.STATE_RESTARTING -> {
                downloadButton.visibility = VISIBLE
//                stateImageView.setImageResource(R.drawable.ic_download_filled)
                stateImageView.visibility = VISIBLE
            }

            DownloadState.STATE_DOWNLOADING -> {
                progressBar.visibility = VISIBLE
                stateImageView.setImageResource(R.drawable.ic_hourglass_empty)
                stateImageView.visibility = VISIBLE
            }

            DownloadState.STATE_COMPLETED -> {
                downloadButton.visibility = GONE
                progressBar.visibility = GONE
                stateImageView.visibility = GONE
            }
            else -> {
                // Do nothing
            }
        }
    }

    private val Int.dp: Int
        get() = (this * context.resources.displayMetrics.density).toInt()
}
