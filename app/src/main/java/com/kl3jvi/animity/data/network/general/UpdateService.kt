package com.kl3jvi.animity.data.network.general

import com.kl3jvi.animity.data.model.ui_models.VersionInfo
import retrofit2.http.GET

interface UpdateService {
    /** The public repository's version file: no token, and no API rate limit on raw files. */
    @GET("/kl3jvi/animity/main/app/versionInfo.json")
    suspend fun getUpdateInfo(): VersionInfo
}
