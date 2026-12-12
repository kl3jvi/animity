package com.kl3jvi.animity.domain.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Genre(
    val name: String = "",
) : Parcelable
