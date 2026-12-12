package com.kl3jvi.animity.ui.widgets

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

class CustomPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val titleView = holder.findViewById(android.R.id.title) as TextView
        val summaryView = holder.findViewById(android.R.id.summary) as TextView
        summaryView.setTextColor(
            ColorStateList.valueOf(
                Color.parseColor("#A0AAB5"),
            ),
        )
        titleView.setTextColor(
            ColorStateList.valueOf(
                Color.parseColor("#FFFFFF"),
            ),
        )
    }
}
