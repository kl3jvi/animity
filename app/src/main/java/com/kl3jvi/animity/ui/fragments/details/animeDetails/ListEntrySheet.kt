package com.kl3jvi.animity.ui.fragments.details.animeDetails

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.kl3jvi.animity.R
import com.kl3jvi.animity.databinding.SheetListEntryBinding
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.domain.model.MediaStatusAnimity
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.COMPLETED
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.DROPPED
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.NOTHING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.PAUSED
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.PLANNING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.REPEATING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.WATCHING
import kotlinx.coroutines.ExperimentalCoroutinesApi

/**
 * Edits the viewer's AniList entry for the anime on the details page: status, episodes watched
 * and score. Shares [DetailsViewModel] with its parent [DetailsFragment], which saves the edit.
 */
@ExperimentalCoroutinesApi
class ListEntrySheet : BottomSheetDialogFragment() {
    private val viewModel: DetailsViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
    )
    private var binding: SheetListEntryBinding? = null

    private var progress = 0
    private val totalEpisodes: Int? get() = viewModel.media.value.episodes?.takeIf { it > 0 }

    override fun getTheme() = R.style.ThemeOverlay_Animity_ListSheet

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = SheetListEntryBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        val views = binding ?: return
        val entry = viewModel.listEntry.value ?: ListEntry()
        progress = entry.progress

        views.animeTitle.text = viewModel.media.value.title.userPreferred
        views.statusChips.check(chipFor(entry.status.takeIf { it != NOTHING } ?: PLANNING))
        views.scoreSlider.value = (entry.score / SCORE_SCALE).roundToHalf()
        views.removeButton.isVisible = entry.isOnList
        showProgress()
        showScore()

        views.progressMinus.setOnClickListener { changeProgress(-1) }
        views.progressPlus.setOnClickListener { changeProgress(+1) }
        views.statusChips.setOnCheckedStateChangeListener { _, _ ->
            // Completed means every episode watched.
            if (selectedStatus() == COMPLETED) totalEpisodes?.let { progress = it }
            showProgress()
        }
        views.scoreSlider.addOnChangeListener { _, _, _ -> showScore() }
        views.saveButton.setOnClickListener {
            val score = (views.scoreSlider.value * SCORE_SCALE).toInt()
            viewModel.saveListEntry(selectedStatus(), progress, score)
            dismiss()
        }
        views.removeButton.setOnClickListener {
            viewModel.removeFromList()
            dismiss()
        }
    }

    /** Steps the episode count; the status follows: the last episode completes, the first starts. */
    private fun changeProgress(delta: Int) {
        val total = totalEpisodes
        progress = (progress + delta).coerceIn(0, total ?: Int.MAX_VALUE)
        val status = selectedStatus()
        when {
            total != null && progress == total && status != REPEATING -> check(COMPLETED)
            progress > 0 && (status == PLANNING || status == COMPLETED) -> check(WATCHING)
        }
        showProgress()
    }

    private fun showProgress() {
        val views = binding ?: return
        val total = totalEpisodes
        views.progressValue.text = if (total != null) "$progress / $total" else "$progress"
        views.progressMinus.setEnabledDimmed(progress > 0)
        views.progressPlus.setEnabledDimmed(total == null || progress < total)
    }

    private fun showScore() {
        val views = binding ?: return
        val score = views.scoreSlider.value
        views.scoreValue.text =
            if (score == 0f) getString(R.string.my_list_unscored) else score.toString().removeSuffix(".0")
    }

    private fun check(status: MediaStatusAnimity) {
        binding?.statusChips?.check(chipFor(status))
    }

    private fun selectedStatus(): MediaStatusAnimity =
        when (binding?.statusChips?.checkedChipId) {
            R.id.statusWatching -> WATCHING
            R.id.statusCompleted -> COMPLETED
            R.id.statusRewatching -> REPEATING
            R.id.statusPaused -> PAUSED
            R.id.statusDropped -> DROPPED
            else -> PLANNING
        }

    private fun chipFor(status: MediaStatusAnimity): Int =
        when (status) {
            WATCHING -> R.id.statusWatching
            COMPLETED -> R.id.statusCompleted
            REPEATING -> R.id.statusRewatching
            PAUSED -> R.id.statusPaused
            DROPPED -> R.id.statusDropped
            PLANNING, NOTHING -> R.id.statusPlanning
        }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    companion object {
        const val TAG = "ListEntrySheet"

        // AniList scores are 0–100; the slider shows 0–10.
        private const val SCORE_SCALE = 10f
    }
}

private fun Float.roundToHalf(): Float = Math.round(this * 2) / 2f

private fun View.setEnabledDimmed(enabled: Boolean) {
    isEnabled = enabled
    alpha = if (enabled) 1f else DISABLED_ALPHA
}

private const val DISABLED_ALPHA = 0.35f
