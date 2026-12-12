package com.kl3jvi.animity.ui.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.epoxy.Carousel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Full-width hero pager: one page per swipe, auto-advances, page dots drawn over the bottom. */
class AutoScrollCarousel
@JvmOverloads
constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : Carousel(context, attrs, defStyle), DefaultLifecycleObserver {
    private var job: Job? = null
    private var lastReportedPage = -1

    /** Called once per page change, after the swipe or auto-advance comes to rest. */
    var onPageSettled: ((Int) -> Unit)? = null

    init {
        addItemDecoration(PageDots(resources.displayMetrics.density))
    }

    override fun getSnapHelperFactory(): SnapHelperFactory =
        object : SnapHelperFactory() {
            override fun buildSnapHelper(context: Context?) = PagerSnapHelper()
        }

    private fun currentPage(): Int =
        (layoutManager as? LinearLayoutManager)?.findFirstCompletelyVisibleItemPosition() ?: 0

    private fun reportPage() {
        val page = currentPage()
        if (page >= 0 && page != lastReportedPage) {
            lastReportedPage = page
            onPageSettled?.invoke(page)
        }
    }

    override fun onScrollStateChanged(state: Int) {
        super.onScrollStateChanged(state)
        if (state == SCROLL_STATE_IDLE) reportPage()
    }

    // Covers the first page, which is laid out without any scroll.
    override fun onLayout(
        changed: Boolean,
        l: Int,
        t: Int,
        r: Int,
        b: Int,
    ) {
        super.onLayout(changed, l, t, r, b)
        reportPage()
    }

    private fun startAutoScroll() {
        job?.cancel()
        job =
            CoroutineScope(Dispatchers.Main).launch {
                while (isActive) {
                    delay(6_000)
                    val count = adapter?.itemCount ?: 0
                    // Don't yank the page out from under a finger.
                    if (count > 1 && scrollState == SCROLL_STATE_IDLE) {
                        smoothScrollToPosition((currentPage().coerceAtLeast(0) + 1) % count)
                    }
                }
            }
    }

    override fun onResume(owner: LifecycleOwner) {
        super.onResume(owner)
        startAutoScroll()
    }

    override fun onPause(owner: LifecycleOwner) {
        super.onPause(owner)
        job?.cancel()
    }

    private class PageDots(density: Float) : ItemDecoration() {
        private val radius = 3.5f * density
        private val gap = 12f * density
        private val bottomOffset = 18f * density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDrawOver(
            canvas: Canvas,
            parent: RecyclerView,
            state: RecyclerView.State,
        ) {
            val count = parent.adapter?.itemCount ?: return
            if (count < 2) return
            val lm = parent.layoutManager as? LinearLayoutManager ?: return
            // Page under the centre of the screen, so the dot flips halfway through a swipe.
            val active =
                parent.findChildViewUnder(parent.width / 2f, parent.height / 2f)
                    ?.let(lm::getPosition) ?: 0
            val startX = parent.width / 2f - (count - 1) * gap / 2f
            val y = parent.height - bottomOffset
            repeat(count) { i ->
                paint.color = if (i == active) Color.WHITE else 0x66FFFFFF
                canvas.drawCircle(startX + i * gap, y, radius, paint)
            }
        }
    }
}
