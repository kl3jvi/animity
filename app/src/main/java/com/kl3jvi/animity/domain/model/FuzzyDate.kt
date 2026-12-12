package com.kl3jvi.animity.domain.model

import android.os.Parcelable
import java.util.Calendar
import kotlinx.parcelize.Parcelize

@Parcelize
data class FuzzyDate(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
) : Parcelable {
    private fun isNull(): Boolean {
        return year == null || month == null || day == null
    }

    companion object {
        fun today(): FuzzyDate =
            Calendar.getInstance().run {
                FuzzyDate(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
            }
    }

    fun getDate(): String {
        return if (!isNull()) {
            "$year/$month/$day"
        } else {
            "Unknown"
        }
    }
}
