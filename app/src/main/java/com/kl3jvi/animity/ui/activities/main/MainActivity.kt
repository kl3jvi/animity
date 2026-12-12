package com.kl3jvi.animity.ui.activities.main

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Dialog
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.fragment.DialogFragmentNavigator
import androidx.navigation.fragment.FragmentNavigator
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.navigation.NavigationBarView
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.analytics.logScreen
import com.kl3jvi.animity.databinding.ActivityMainBinding
import com.kl3jvi.animity.settings.Settings
import com.kl3jvi.animity.ui.fragments.settings.SettingsFragment
import com.kl3jvi.animity.utils.BottomNavScrollListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.pow
import kotlinx.coroutines.ExperimentalCoroutinesApi

@ExperimentalCoroutinesApi
@AndroidEntryPoint
class MainActivity : AppCompatActivity(), BottomNavScrollListener {
    lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration
    private val viewModel: MainViewModel by viewModels()

    @Inject
    lateinit var settings: Settings

    @Inject
    lateinit var analytics: Analytics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.appToolbar)
        applySystemBarInsets()

        viewModel()
        val navView: NavigationBarView = binding.navView as NavigationBarView
        navController = findNavController(R.id.nav_host_fragment_activity_main)
        appBarConfiguration =
            AppBarConfiguration(
                setOf(
                    R.id.navigation_home,
                    R.id.navigation_favorites,
                    R.id.navigation_downloads,
                    R.id.navigation_explore,
                ),
            )

        // Setting up the action bar with the navigation controller.
        setupActionBarWithNavController(
            navController,
            appBarConfiguration,
        )
        navView.setupWithNavController(navController)
        setBottomBarVisibility()
        logScreenViews()

        settings.openCount += 1
        if (shouldShowDialog(settings.openCount) && !settings.maybeLater) {
            showDonationDialog()
        }
    }

    /** One screen_view per destination, named after its fragment: "DetailsFragment" → "Details". */
    private fun logScreenViews() {
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val screenClass =
                when (destination) {
                    is FragmentNavigator.Destination -> destination.className
                    is DialogFragmentNavigator.Destination -> destination.className
                    else -> resources.getResourceEntryName(destination.id)
                }.substringAfterLast('.')
            logScreen(analytics, screenClass.removeSuffix("Fragment"), screenClass)
        }
    }

    // Edge-to-edge: the toolbar takes the status bar height; content keeps clear of the bottom nav
    // plus the gesture bar. BottomNavigationView pads itself for the gesture bar.
    private fun applySystemBarInsets() {
        val navHost = findViewById<View>(R.id.nav_host_fragment_activity_main)
        val baseBottom = navHost.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appToolbar.updatePadding(top = bars.top)
            navHost.updatePadding(bottom = baseBottom + bars.bottom)
            insets
        }
    }

    private fun shouldShowDialog(openCount: Int): Boolean {
        val threshold = 5
        val base = 2.0
        val modulus = 10

        val exponent = 1 + (openCount / threshold)
        val randomizedValue = (base.pow(exponent) % modulus).toInt()

        val targetOpenCount = threshold + randomizedValue

        Log.e("Target Open Count", targetOpenCount.toString())

        return openCount == targetOpenCount
    }

    private fun showDonationDialog() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.donate_dialog)

        // Set up toolbar
        val toolbar: Toolbar = dialog.findViewById(R.id.toolbar)
        toolbar.title = "Support Us"

        // Buttons
        val btnDonate: Button = dialog.findViewById(R.id.btnDonate)
        val btnLater: Button = dialog.findViewById(R.id.btnLater)

        btnDonate.setOnClickListener {
            // Handle donation action here
            openDonationPage()
            settings.maybeLater = true
            dialog.dismiss()
        }

        btnLater.setOnClickListener {
            dialog.dismiss()
            settings.maybeLater = true
        }
        val window = dialog.window
        val width = (resources.displayMetrics.widthPixels * 0.90).toInt() // 90% of screen width
        window?.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)

        dialog.show()
    }

    private fun openDonationPage() {
        CustomTabsIntent.Builder()
            .build()
            .launchUrl(this, Uri.parse(SettingsFragment.KOFI_URL))
    }

    // Hiding the bottom navigation bar.
    private fun hideBottomNavBar() {
        binding.navView.animate().translationY(binding.navView.height.toFloat())
            .setInterpolator(AccelerateInterpolator())
            .setListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        super.onAnimationEnd(animation)
                        binding.navView.isVisible = false
                    }
                },
            ).duration = ANIMATION_DURATION
    }

    // Showing the bottom navigation bar.
    private fun showBottomNavBar() {
        binding.navView.animate().translationY(0f).setInterpolator(DecelerateInterpolator())
            .setListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        super.onAnimationStart(animation)
                        binding.navView.isVisible = true
                    }
                },
            ).duration = ANIMATION_DURATION
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp(appBarConfiguration)
    }

    private fun setBottomBarVisibility() {
        navController.addOnDestinationChangedListener { _, destination, _ ->
            // These screens draw their own header (hero image, banner or large title).
            val ownHeader =
                setOf(
                    R.id.navigation_home,
                    R.id.navigation_details,
                    R.id.navigation_explore,
                    R.id.navigation_favorites,
                    R.id.navigation_downloads,
                    R.id.navigation_profile,
                    R.id.theirProfile,
                )
            if (destination.id in ownHeader) {
                supportActionBar?.hide()
            } else {
                supportActionBar?.show()
            }
            if (destination.id in
                arrayOf(
                        R.id.navigation_details,
                        R.id.reviewDetailsFragment,
                        R.id.settingsFragment,
                        R.id.scheduleFragment,
                        R.id.theirProfile,
                        R.id.navigation_downloaded_episodes,
                        R.id.seeAllFragment,
                    )
            ) {
                hideBottomNavBar()
            } else {
                showBottomNavBar()
            }
        }
    }

    override fun onScrollDown() = hideBottomNavBar()

    override fun onScrollUp() = showBottomNavBar()

    companion object {
        const val ANIMATION_DURATION = 200L
    }
}
