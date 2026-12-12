package com.kl3jvi.animity.ui.fragments.settings

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.preference.DropDownPreference
import androidx.preference.Preference
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.data.enums.DnsTypes
import com.kl3jvi.animity.settings.Settings
import com.kl3jvi.animity.settings.toJson
import com.kl3jvi.animity.ui.activities.login.LoginActivity
import com.kl3jvi.animity.ui.activities.main.MainViewModel
import com.kl3jvi.animity.ui.widgets.ColorSwitchPreferenceCompat
import com.kl3jvi.animity.ui.widgets.CustomPreference
import com.kl3jvi.animity.utils.configurePreference
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SettingsFragment : PreferenceFragmentCompat() {
    @Inject
    lateinit var settings: Settings

    @Inject
    lateinit var analytics: Analytics

    private val viewModel by viewModels<SettingsViewModel>()
    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        setPreferencesFromResource(R.xml.root_preferences, rootKey)
    }

    override fun onResume() {
        super.onResume()
        setupPreferences()
    }

    private fun setupPreferences() {
        configurePreference<DropDownPreference>(
            R.string.dns_provider,
            settings.preferences,
        ) { entries = DnsTypes.dnsEntries }

        configurePreference<SeekBarPreference>(
            R.string.skip_delay,
            settings.preferences,
        ) { seekBarIncrement = 1000 }

        configurePreference<SeekBarPreference>(
            R.string.forward_seek,
            settings.preferences,
        ) { seekBarIncrement = 1000 }

        configurePreference<SeekBarPreference>(
            R.string.backward_seek,
            settings.preferences,
        ) { seekBarIncrement = 1000 }

        configurePreference<ColorSwitchPreferenceCompat>(R.string.pip, settings.preferences)

        configurePreference<CustomPreference>(
            R.string.donation,
            settings.preferences,
            clickListener = {
                CustomTabsIntent.Builder()
                    .build()
                    .launchUrl(requireContext(), Uri.parse(KOFI_URL))
                analytics.donate()
                true
            },
        )

        configurePreference<CustomPreference>(
            R.string.extensions_key,
            settings.preferences,
            clickListener = {
                findNavController().navigate(R.id.toExtensions)
                true
            },
        )

        configurePreference<CustomPreference>(
            R.string.check_for_update_key,
            settings.preferences,
            ::checkUpdates,
        )

        configurePreference<DropDownPreference>(
            R.string.episode_chunk,
            settings.preferences,
        )

        configurePreference<CustomPreference>(
            R.string.log_out_key,
            settings.preferences,
            clickListener = {
                confirmLogOut()
                true
            },
        )
    }

    private fun confirmLogOut() {
        val activity = requireActivity()
        MaterialAlertDialogBuilder(activity, R.style.LogOutDialog)
            .setTitle(R.string.log_out_confirm_title)
            .setMessage(R.string.log_out_confirm_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.log_out) { _, _ ->
                analytics.logout()
                mainViewModel.logOut()
                activity.startActivity(
                    Intent(activity, LoginActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
            }.show()
    }

    private fun checkUpdates(preference: Preference): Boolean {
//        collect(viewModel.versionInfo) {
//            Log.e("URLJAAA", it.Animity?.universal?.direct_link.orEmpty())
//            it.Animity?.let {
//                val manager =
//                    DownloadManager.Builder(requireActivity()).run {
//                        apkUrl(it.universal.direct_link)
//                        apkName("animity.apk")
//                        smallIcon(R.mipmap.ic_launcher)
//                        apkVersionCode(it.universal.versionCode)
//                        apkVersionName(it.universal.versionName)
//                        apkSize(it.universal.apkSize)
//                        apkDescription(it.universal.update_message)
//                        apkVersionCode(BuildConfig.VERSION_CODE + 1)
//                    }
//                if (it.universal.versionCode > BuildConfig.VERSION_CODE) {
//                    manager.build()
//                        .download()
//                } else {
//                    showNoUpdate()
//                }
//            }
//        }
        return false
    }

    private fun showNoUpdate() {
        AlertDialog.Builder(requireContext())
            .setTitle("Update Check")
            .setMessage("No updates available at the moment.")
            .setPositiveButton(android.R.string.ok) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    companion object {
        const val KOFI_URL = "https://ko-fi.com/kl3jvi"
    }
}
