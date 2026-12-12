package com.kl3jvi.animity.ui.activities.intro

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.isInvisible
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.button.MaterialButton
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.analytics.logScreen
import com.kl3jvi.animity.settings.Settings
import com.kl3jvi.animity.ui.activities.login.LoginActivity
import com.kl3jvi.animity.utils.drawEdgeToEdge
import com.kl3jvi.animity.utils.padBottomForNavBar
import com.kl3jvi.animity.utils.padTopForStatusBar
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi

/** First-run onboarding: three swipeable pages, then on to sign-in. Shown once. */
@OptIn(ExperimentalCoroutinesApi::class)
@AndroidEntryPoint
class IntroActivity : AppCompatActivity() {
    @Inject
    lateinit var settings: Settings

    @Inject
    lateinit var analytics: Analytics

    private val pages by lazy {
        listOf(
            IntroItem(
                getString(R.string.welcome_to_animity),
                getString(R.string.desc_1),
                "https://i.pinimg.com/564x/d9/f5/32/d9f532bc8fc9f385d1bba7588585fa9b.jpg",
            ),
            IntroItem(
                getString(R.string.discover),
                getString(R.string.desc_2),
                "https://i.pinimg.com/564x/23/6e/5a/236e5af3426b5e01ac1e6948712721a7.jpg",
            ),
            IntroItem(
                getString(R.string.enjoy),
                getString(R.string.desc_3),
                "https://i.pinimg.com/736x/2f/be/26/2fbe26e1ea1e812333f3b64435a25604.jpg",
            ),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (settings.introOpenCount >= 1) {
            openLogin()
            return
        }
        drawEdgeToEdge()
        setContentView(R.layout.activity_intro)
        if (savedInstanceState == null) logScreen(analytics, "Onboarding", "IntroActivity")
        findViewById<View>(R.id.topBar).padTopForStatusBar()
        findViewById<View>(R.id.controls).padBottomForNavBar()

        val pager = findViewById<ViewPager2>(R.id.view_pager)
        pager.offscreenPageLimit = pages.size // art for every page loads up front
        pager.adapter = IntroPagerAdapter().apply { submitList(pages) }

        val dots = findViewById<LinearLayout>(R.id.dots)
        repeat(pages.size) { dots.addView(View(this).apply { setBackgroundResource(R.drawable.onboarding_dot) }) }

        pager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) = showPage(position)
            },
        )
        findViewById<View>(R.id.next).setOnClickListener {
            if (pager.currentItem == pages.lastIndex) finishIntro(skipped = false) else pager.currentItem += 1
        }
        findViewById<View>(R.id.skip).setOnClickListener { finishIntro(skipped = true) }
        showPage(pager.currentItem) // the callback only fires on a page change
    }

    /** Fades in the page's copy, moves the dot and names the next step. */
    private fun showPage(position: Int) {
        val page = pages[position]
        val isLast = position == pages.lastIndex
        listOf(
            findViewById<TextView>(R.id.introTitle).apply { text = page.title },
            findViewById<TextView>(R.id.introDescription).apply { text = page.description },
        ).forEach { view ->
            view.alpha = 0f
            view.animate().alpha(1f).setDuration(COPY_FADE_MS).start()
        }
        findViewById<MaterialButton>(R.id.next).setText(if (isLast) R.string.get_started else R.string.next_intro)
        findViewById<View>(R.id.skip).isInvisible = isLast
        findViewById<LinearLayout>(R.id.dots).children.forEachIndexed { index, dot ->
            val selected = index == position
            dot.layoutParams =
                LinearLayout.LayoutParams(dp(if (selected) 20 else 6), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    marginStart = if (index == 0) 0 else dp(6)
                }
            dot.alpha = if (selected) 1f else 0.35f
        }
    }

    private fun finishIntro(skipped: Boolean) {
        settings.introOpenCount += 1
        analytics.onboardingComplete(skipped)
        openLogin()
    }

    private fun openLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val COPY_FADE_MS = 250L
    }
}
