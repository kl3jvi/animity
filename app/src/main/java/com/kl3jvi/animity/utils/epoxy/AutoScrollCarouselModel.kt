package com.kl3jvi.animity.utils.epoxy

import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import com.airbnb.epoxy.CarouselModel_
import com.kl3jvi.animity.ui.widgets.AutoScrollCarousel

class AutoScrollCarouselModel(
    private val lifecycleOwner: LifecycleOwner,
    private val onPageSettled: (Int) -> Unit,
) : CarouselModel_() {
    override fun buildView(parent: ViewGroup): AutoScrollCarousel {
        return AutoScrollCarousel(parent.context).also {
            lifecycleOwner.lifecycle.addObserver(it)
            it.onPageSettled = onPageSettled
        }
    }
}
