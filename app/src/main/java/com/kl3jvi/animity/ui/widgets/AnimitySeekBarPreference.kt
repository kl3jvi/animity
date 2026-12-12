package com.kl3jvi.animity.ui.widgets

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.PreferenceViewHolder
import androidx.preference.SeekBarPreference
import com.kl3jvi.animity.R

class AnimitySeekBarPreference(context: Context, attrs: AttributeSet) :
    SeekBarPreference(context, attrs) {

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val titleView = holder.findViewById(android.R.id.title) as TextView
        val seekbarValue = holder.findViewById(androidx.preference.R.id.seekbar_value) as TextView
        titleView.setTextColor(ColorStateList.valueOf(Color.parseColor("#FFFFFF")))
        seekbarValue.setTextColor(ColorStateList.valueOf(Color.parseColor("#FFFFFF")))
    }
}