package com.kl3jvi.animity.data.model.ui_models

import com.kl3jvi.animity.domain.model.AniListMedia

data class ProfileRow(
    val title: String = "",
    val anime: List<AniListMedia> = emptyList(),
)
