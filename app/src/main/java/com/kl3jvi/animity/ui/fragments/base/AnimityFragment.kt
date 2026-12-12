package com.kl3jvi.animity.ui.fragments.base

import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment
import com.kl3jvi.animity.ui.fragments.StateManager
import com.kl3jvi.animity.ui.fragments.StateManagerFactory
import com.kl3jvi.animity.utils.BottomNavScrollListener

abstract class AnimityFragment(
    @LayoutRes contentLayoutId: Int,
) : Fragment(contentLayoutId), StateManagerFactory {
    val listener: BottomNavScrollListener by lazy {
        requireActivity() as BottomNavScrollListener
    }

    abstract fun showLoading(show: Boolean)

    abstract fun handleError(e: Throwable)

    override fun create(): StateManager {
        return object : StateManager() {
            override fun showLoadingState(show: Boolean) = showLoading(show)

            override fun handleErrorState(e: Throwable) = handleError(e)
        }
    }
}
