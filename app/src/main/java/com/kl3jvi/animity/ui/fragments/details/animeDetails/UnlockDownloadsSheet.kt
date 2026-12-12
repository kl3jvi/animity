package com.kl3jvi.animity.ui.fragments.details.animeDetails

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.getSystemService
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.donation.UnlockStatus
import com.kl3jvi.animity.databinding.SheetUnlockDownloadsBinding
import com.kl3jvi.animity.ui.fragments.settings.SettingsFragment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Walks the user through the donation unlock: copy the account's code, donate on Ko-fi with the
 * code in the message, come back. Once the user has gone to donate, it checks the server every few
 * seconds while on screen and closes itself on unlock. Shares the activity scoped
 * [DetailsViewModel] with [EpisodeContainer], whose download buttons open it.
 */
@ExperimentalCoroutinesApi
class UnlockDownloadsSheet : BottomSheetDialogFragment() {
    private val viewModel: DetailsViewModel by activityViewModels()
    private var binding: SheetUnlockDownloadsBinding? = null
    private var code: String? = null
    private var wentToDonate = false
    private var checking: Job? = null

    override fun getTheme() = R.style.ThemeOverlay_Animity_ListSheet

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = SheetUnlockDownloadsBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        wentToDonate = savedInstanceState?.getBoolean(KEY_WENT_TO_DONATE) ?: false
        binding?.copyButton?.setOnClickListener { copyCode(confirm = true) }
        startChecking()
    }

    private fun startChecking() {
        checking?.cancel()
        showLoading()
        checking = viewLifecycleOwner.lifecycleScope.launch {
            // Restarts each time the user comes back from Ko-fi.
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                do {
                    if (show(viewModel.unlockStatus())) return@repeatOnLifecycle
                    if (wentToDonate) delay(POLL_INTERVAL_MS)
                } while (wentToDonate)
            }
        }
    }

    private fun showLoading() {
        val views = binding ?: return
        views.codeStep.isVisible = true
        views.codeLoading.isVisible = code == null
        views.codeText.isInvisible = code == null
        views.copyButton.isVisible = code != null
        views.actionButton.isVisible = true
        views.actionButton.isEnabled = code != null
        views.actionButton.setText(R.string.unlock_downloads_donate)
        views.actionButton.setOnClickListener { goDonate() }
        showStatus(null)
    }

    /** Returns true when downloads are unlocked and the sheet is closing. */
    private fun show(status: UnlockStatus): Boolean {
        val views = binding ?: return true
        when (status) {
            UnlockStatus.Unlocked -> {
                Toast.makeText(requireContext(), R.string.unlock_downloads_done, Toast.LENGTH_LONG).show()
                dismiss()
                return true
            }
            is UnlockStatus.Locked -> {
                code = status.code
                views.codeText.text = status.code
                views.codeText.isInvisible = false
                views.codeLoading.isVisible = false
                views.copyButton.isVisible = true
                views.actionButton.isEnabled = true
                showStatus(if (wentToDonate) R.string.unlock_downloads_waiting else null)
            }
            UnlockStatus.LoginRequired -> {
                views.codeStep.isVisible = false
                views.actionButton.isVisible = false
                showStatus(R.string.unlock_downloads_login)
            }
            UnlockStatus.Error -> {
                showStatus(R.string.unlock_downloads_error)
                // With a code on screen the user can still donate, and the check keeps retrying.
                if (code == null) {
                    views.codeStep.isVisible = false
                    views.actionButton.isEnabled = true
                    views.actionButton.setText(R.string.unlock_downloads_retry)
                    views.actionButton.setOnClickListener { startChecking() }
                }
            }
        }
        return false
    }

    private fun goDonate() {
        copyCode(confirm = false)
        wentToDonate = true
        CustomTabsIntent.Builder().build().launchUrl(requireContext(), Uri.parse(SettingsFragment.KOFI_URL))
    }

    private fun copyCode(confirm: Boolean) {
        val code = code ?: return
        requireContext().getSystemService<ClipboardManager>()
            ?.setPrimaryClip(ClipData.newPlainText(getString(R.string.unlock_downloads_step_copy), code))
        // Android 13 and later confirm copies on their own.
        if (confirm && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(requireContext(), R.string.unlock_downloads_copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showStatus(text: Int?) {
        binding?.statusText?.apply {
            if (text != null) setText(text)
            isVisible = text != null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_WENT_TO_DONATE, wentToDonate)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    companion object {
        const val TAG = "UnlockDownloadsSheet"
        private const val KEY_WENT_TO_DONATE = "wentToDonate"
        private const val POLL_INTERVAL_MS = 5_000L
    }
}
