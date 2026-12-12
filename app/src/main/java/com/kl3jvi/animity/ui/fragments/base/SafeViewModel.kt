package com.kl3jvi.animity.ui.fragments.base

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

abstract class SafeViewModel : ViewModel() {
    private val _errorState = MutableStateFlow<Throwable?>(null)
    val errorState: StateFlow<Throwable?> get() = _errorState

    val coroutineErrorHandler =
        CoroutineExceptionHandler { _, throwable ->
            throwable.printStackTrace()
            _errorState.update { throwable }
        }

    fun clearErrorState() {
        _errorState.update { null }
    }
}
