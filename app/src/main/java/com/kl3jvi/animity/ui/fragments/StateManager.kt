package com.kl3jvi.animity.ui.fragments

abstract class StateManager {
    abstract fun showLoadingState(show: Boolean)

    abstract fun handleErrorState(e: Throwable)
}

interface StateManagerFactory {
    fun create(): StateManager
}
