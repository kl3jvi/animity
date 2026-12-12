package com.kl3jvi.animity.ui.fragments.settings

import androidx.lifecycle.ViewModel
import com.kl3jvi.animity.domain.repositories.DetailsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
@Inject
constructor(detailsRepository: DetailsRepository) : ViewModel()
