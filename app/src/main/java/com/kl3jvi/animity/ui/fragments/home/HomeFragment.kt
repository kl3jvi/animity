package com.kl3jvi.animity.ui.fragments.home

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.RecyclerView
import com.azhon.appupdate.manager.DownloadManager
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.kl3jvi.animity.BuildConfig
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.bindings.setAvatarImage
import com.kl3jvi.animity.databinding.FragmentHomeBinding
import com.bumptech.glide.Glide
import com.kl3jvi.animity.ui.activities.main.MainViewModel
import com.kl3jvi.animity.ui.fragments.base.AnimityFragment
import com.kl3jvi.animity.ui.fragments.notifications.NotificationBottomSheetFragment
import com.kl3jvi.animity.utils.Constants.Companion.showSnack
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.epoxy.withModels
import com.kl3jvi.animity.utils.handleUiState
import com.kl3jvi.animity.utils.nav
import com.onesignal.OneSignal
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch

private const val LIGHT_BACKGROUND_LUMINANCE = 0.18 // above this, black text out-contrasts white

// Average darkening the hero_top_scrim gradient adds over the top-bar strip.
private const val TOP_SCRIM_AVG_ALPHA = 0.25f

// Mean relative luminance of the top ~16% of the image (the part under the status bar + top bar),
// as seen through the top scrim.
private fun Bitmap.topStripLuminance(): Double {
    val rows = (height * 0.16f).toInt().coerceAtLeast(1)
    val pixels = IntArray(width * rows)
    getPixels(pixels, 0, width, 0, 0, width, rows)
    return pixels.sumOf {
        ColorUtils.calculateLuminance(ColorUtils.blendARGB(it, Color.BLACK, TOP_SCRIM_AVG_ALPHA))
    } / pixels.size
}

@ExperimentalCoroutinesApi
@AndroidEntryPoint
class HomeFragment : AnimityFragment(R.layout.fragment_home), CoroutineScope {
    private val viewModel: HomeViewModel by viewModels()
    private val mainViewModel: MainViewModel by activityViewModels()
    private var binding: FragmentHomeBinding? = null
    private var heroUrls: List<String> = emptyList()
    private var heroTarget: CustomTarget<Bitmap>? = null
    private var heroIsLight = false
    private var toolbarIsSolid = false

    override val coroutineContext: CoroutineContext
        get() = Dispatchers.Main

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                handleNotifications()
            } else {
                if (shouldShowRequestPermissionRationale(POST_NOTIFICATIONS)) {
                    showPermissionExplanationDialog()
                } else {
                    startActivity(
                        Intent(ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", requireContext().packageName, null)
                        },
                    )
                }
            }
        }

    @Inject
    lateinit var analytics: Analytics

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentHomeBinding.bind(view)
        fetchHomeData()
        binding?.notificationsButton?.setOnClickListener { handleNotifications() }
        binding?.profileAvatar?.setOnClickListener {
            nav(R.id.navigation_home, HomeFragmentDirections.toProfile())
        }
        collect(mainViewModel.avatarUrl) { url -> binding?.profileAvatar?.setAvatarImage(url) }
        binding?.homeToolbar?.let { toolbar ->
            val baseTop = toolbar.paddingTop
            ViewCompat.setOnApplyWindowInsetsListener(toolbar) { v, insets ->
                v.updatePadding(top = baseTop + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
                insets
            }
        }
        fadeToolbarOnScroll()
    }

    // Toolbar starts transparent over the hero and turns solid once the hero scrolls away.
    private fun fadeToolbarOnScroll() {
        val toolbar = binding?.homeToolbar ?: return
        val solid = ContextCompat.getColor(requireContext(), R.color.colorPrimary)
        val fadeDistance = resources.getDimension(R.dimen.hero_height) / 2
        toolbar.setBackgroundColor(Color.TRANSPARENT)
        binding?.mainRv?.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    val fraction = (rv.computeVerticalScrollOffset() / fadeDistance).coerceIn(0f, 1f)
                    toolbar.setBackgroundColor(ColorUtils.setAlphaComponent(solid, (fraction * 255).toInt()))
                    toolbarIsSolid = fraction >= 0.5f
                    applyTopBarContrast()
                }
            },
        )
    }

    /**
     * Samples the strip of the settled hero page that sits under the top bar and picks whichever
     * of white or dark content contrasts more with it (WCAG relative luminance).
     */
    private fun onHeroPageSettled(page: Int) {
        val url = heroUrls.getOrNull(page) ?: return
        heroTarget?.let { Glide.with(this).clear(it) }
        heroTarget =
            Glide.with(this).asBitmap().load(url).override(36, 54).into(
                object : CustomTarget<Bitmap>() {
                    override fun onResourceReady(bitmap: Bitmap, transition: Transition<in Bitmap>?) {
                        heroIsLight = bitmap.topStripLuminance() > LIGHT_BACKGROUND_LUMINANCE
                        applyTopBarContrast()
                    }

                    override fun onLoadCleared(placeholder: Drawable?) = Unit
                },
            )
    }

    private fun applyTopBarContrast() {
        val dark = heroIsLight && !toolbarIsSolid && isResumed
        val color = ContextCompat.getColor(requireContext(), if (dark) R.color.black else R.color.white)
        binding?.homeWordmark?.setTextColor(color)
        binding?.notificationsButton?.imageTintList = ColorStateList.valueOf(color)
        WindowCompat.getInsetsController(requireActivity().window, requireView())
            .isAppearanceLightStatusBars = dark
    }

    override fun onResume() {
        super.onResume()
        applyTopBarContrast()
        viewModel.refreshContinueWatching()
    }

    // Other screens assume light status bar icons on a dark bar.
    override fun onPause() {
        super.onPause()
        WindowCompat.getInsetsController(requireActivity().window, requireView())
            .isAppearanceLightStatusBars = false
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun handleNotifications() {
        launch {
            if (OneSignal.Notifications.requestPermission(true)) {
                val bottomSheetFragment = NotificationBottomSheetFragment()
                bottomSheetFragment.show(childFragmentManager, bottomSheetFragment.tag)
            }
        }
    }

    private fun fetchHomeData() {
        // The row is read when models build; rebuild when it changes after the first load.
        collect(viewModel.continueWatching) {
            // No controller until home data has loaded; that first build reads the row itself.
            binding?.mainRv?.takeIf { rv -> rv.adapter != null }?.requestModelBuild()
        }
        collect(viewModel.homeDataUiState) { result ->
            handleUiState(
                uiState = result,
                contentView = binding?.mainRv!!,
                loadingView = binding?.loading!!,
                errorAction = ::handleError,
                contentAction = {
                    heroUrls = it.hero.map { media -> media.coverImage.extraLarge }
                    binding?.mainRv?.withModels(listener) {
                        buildHome(
                            it,
                            viewModel.continueWatching.value,
                            resources,
                            analytics,
                            viewLifecycleOwner,
                            ::onHeroPageSettled,
                        ) { _, versionInfo ->
                            versionInfo.Animity?.let {
                                val manager =
                                    DownloadManager.Builder(requireActivity()).run {
                                        apkUrl(it.universal.direct_link)
                                        apkName("animity.apk")
                                        smallIcon(R.mipmap.ic_launcher)
                                        apkVersionCode(it.universal.versionCode)
                                        apkVersionName(it.universal.versionName)
                                        apkSize(it.universal.apkSize)
                                        forcedUpgrade(true)
                                        apkDescription(it.universal.update_message)
                                        apkVersionCode(BuildConfig.VERSION_CODE + 1)
                                    }
                                manager.showNotification(true)
                                manager.build().download()
                            }
                        }
                    }
                },
            )
        }
    }

    override fun showLoading(show: Boolean) = Unit

    override fun handleError(e: Throwable) = showSnack(binding?.root, e.message)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun showPermissionExplanationDialog() {
        val dialog =
            MaterialAlertDialogBuilder(requireContext(), R.style.CustomAlertDialog)
                .setMessage(getString(R.string.permission_title))
                .setPositiveButton(getString(R.string.yes)) { _, _ ->
                    requestPermissionLauncher.launch(POST_NOTIFICATIONS)
                }
                .setNegativeButton(getString(R.string.show_later)) { dialog, _ ->
                    dialog.dismiss()
                }
                .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.green_theme,
                    ),
                )
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                .setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.green_theme,
                    ),
                )
            dialog.window?.setBackgroundDrawableResource(R.color.colorPrimary)

            // Set the text color to white
            val textViewId =
                dialog.context.resources.getIdentifier("android:id/title", null, null)
            val textView = dialog.findViewById<TextView>(textViewId)
            textView?.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.white,
                ),
            )

            val messageViewId =
                dialog.context.resources.getIdentifier("android:id/message", null, null)
            val messageView = dialog.findViewById<TextView>(messageViewId)
            messageView?.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.white,
                ),
            )
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        heroTarget = null
        binding = null
    }
}
