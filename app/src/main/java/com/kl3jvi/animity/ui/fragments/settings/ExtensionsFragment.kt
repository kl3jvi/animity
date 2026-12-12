package com.kl3jvi.animity.ui.fragments.settings

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.kl3jvi.animity.R
import com.kl3jvi.animity.extensions.AvailableExtension
import com.kl3jvi.animity.extensions.ExtensionManager
import com.kl3jvi.animity.extensions.ExtensionsState
import com.kl3jvi.animity.extensions.InstalledExtension
import com.kl3jvi.animity.ui.widgets.CustomPreference
import com.kl3jvi.animity.utils.logError
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Repositories and the extensions they offer. Built from [ExtensionManager.state] each time it
 * changes; repositories are fetched again whenever the screen opens.
 */
@AndroidEntryPoint
class ExtensionsFragment : PreferenceFragmentCompat() {
    @Inject
    lateinit var manager: ExtensionManager

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { manager.refresh() }
                manager.state.collect(::show)
            }
        }
    }

    private fun show(state: ExtensionsState) {
        val screen = preferenceScreen
        screen.removeAll()

        val repos = category(R.string.extensions_repositories)
        for (repo in state.repos) {
            repos += item(repo.name ?: repo.url, repo.error ?: repo.url) { confirmRemoveRepo(repo.url, repo.name ?: repo.url) }
        }
        repos += item(getString(R.string.extensions_add_repository), getString(R.string.extensions_add_repository_summary)) {
            askForRepo()
        }

        val extensions = category(R.string.extensions_title)
        val available = state.repos.flatMap { it.extensions }.groupBy { it.id }
            .mapValues { (_, offers) -> offers.maxBy { it.version } }
        val installed = state.installed.associateBy { it.id }
        val ids = (installed.keys + available.keys).sortedBy { (available[it]?.name ?: installed[it]?.name)?.lowercase() }
        if (ids.isEmpty()) {
            extensions += item(getString(R.string.extensions_none), getString(R.string.extensions_none_summary)) { }
        }
        for (id in ids) {
            val offer = available[id]
            val local = installed[id]
            extensions += item(offer?.name ?: local!!.name, status(offer, local)) { act(offer, local) }
        }
    }

    private fun status(offer: AvailableExtension?, local: InstalledExtension?): String =
        when {
            offer != null && !offer.isSupported -> getString(R.string.extensions_needs_update)
            local == null -> getString(R.string.extensions_not_installed, offer!!.version)
            offer != null && offer.version > local.version ->
                getString(R.string.extensions_update_available, local.version, offer.version)
            else -> getString(R.string.extensions_installed, local.version)
        }

    private fun act(offer: AvailableExtension?, local: InstalledExtension?) {
        val name = offer?.name ?: local?.name ?: return
        val canInstall = offer != null && offer.isSupported && (local == null || offer.version > local.version)
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.LogOutDialog).setTitle(name)
        if (canInstall) {
            dialog.setPositiveButton(if (local == null) R.string.extensions_install else R.string.extensions_update) { _, _ ->
                run(getString(R.string.extensions_installed_toast, name)) { manager.install(offer!!) }
            }
        }
        if (local != null) {
            dialog.setNeutralButton(R.string.extensions_remove) { _, _ ->
                run(getString(R.string.extensions_removed_toast, name)) { manager.uninstall(local.id) }
            }
        }
        dialog.setNegativeButton(R.string.action_cancel, null).show()
    }

    private fun askForRepo() {
        val context = requireContext()
        val input = EditText(context).apply {
            hint = getString(R.string.extensions_repository_hint)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
        }
        val padding = (20 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(context).apply {
            setPadding(padding, 0, padding, 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(context, R.style.LogOutDialog)
            .setTitle(R.string.extensions_add_repository)
            .setMessage(R.string.extensions_add_repository_warning)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.extensions_add) { _, _ ->
                val url = input.text.toString()
                lifecycleScope.launch {
                    val error = manager.addRepo(url)
                    toast(error ?: getString(R.string.extensions_repository_added))
                }
            }
            .show()
    }

    private fun confirmRemoveRepo(url: String, name: String) {
        MaterialAlertDialogBuilder(requireContext(), R.style.LogOutDialog)
            .setTitle(name)
            .setMessage(R.string.extensions_remove_repository_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.extensions_remove) { _, _ -> lifecycleScope.launch { manager.removeRepo(url) } }
            .show()
    }

    private fun run(done: String, action: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                action()
                toast(done)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError(e)
                toast(e.message ?: getString(R.string.extensions_failed))
            }
        }
    }

    private fun toast(text: String) {
        context?.let { Toast.makeText(it, text, Toast.LENGTH_LONG).show() }
    }

    private fun category(title: Int): PreferenceCategory =
        PreferenceCategory(requireContext()).apply {
            setTitle(title)
            isIconSpaceReserved = false
            preferenceScreen.addPreference(this)
        }

    private fun item(title: String, summary: String, onClick: () -> Unit): Preference =
        CustomPreference(requireContext()).apply {
            this.title = title
            this.summary = summary
            isIconSpaceReserved = false
            setOnPreferenceClickListener {
                onClick()
                true
            }
        }

    private operator fun PreferenceCategory.plusAssign(preference: Preference) {
        addPreference(preference)
    }
}
