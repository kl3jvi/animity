package com.kl3jvi.animity.domain.model
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Episodes(
    val title: String? = "",
    val thumbnail: String? = "",
    val url: String? = null,
) : Parcelable
