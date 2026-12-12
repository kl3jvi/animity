package com.kl3jvi.animity.ui.activities.player

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.view.isVisible
import com.kl3jvi.animity.databinding.PlaybackOptionRowBinding

internal data class PlaybackOption(val title: String, val detail: String?, val onClick: () -> Unit)

internal class PlaybackOptionAdapter(context: Context, options: List<PlaybackOption>) :
    ArrayAdapter<PlaybackOption>(context, 0, options) {
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val row = convertView?.let(PlaybackOptionRowBinding::bind)
            ?: PlaybackOptionRowBinding.inflate(LayoutInflater.from(context), parent, false)
        val option = checkNotNull(getItem(position))
        row.playbackOptionTitle.text = option.title
        row.playbackOptionDetail.text = option.detail
        row.playbackOptionDetail.isVisible = !option.detail.isNullOrBlank()
        return row.root
    }
}
