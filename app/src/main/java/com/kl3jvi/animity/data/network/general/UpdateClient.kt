package com.kl3jvi.animity.data.network.general

import com.kl3jvi.animity.data.model.ui_models.VersionInfo
import javax.inject.Inject

class UpdateClient
@Inject
constructor(
    private val updateService: UpdateService,
) {
    suspend fun getUpdateInfo(): VersionInfo = updateService.getUpdateInfo()
}
