package com.kl3jvi.animity.ui.fragments.details.animeDetails

import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.View.GONE
import android.view.View.VISIBLE
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.work.WorkInfo
import androidx.work.WorkManager
import coil.load
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import com.kl3jvi.animity.R
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.databinding.FragmentDetailsBinding
import com.kl3jvi.animity.domain.model.Genre
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.domain.model.MediaStatusAnimity
import com.kl3jvi.animity.ui.activities.player.playEpisode
import com.kl3jvi.animity.utils.collect
import com.kl3jvi.animity.utils.parseTime
import com.kl3jvi.animity.utils.setHtmlText
import com.kl3jvi.animity.workers.WatchProgressWorker
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.properties.Delegates
import kotlinx.coroutines.ExperimentalCoroutinesApi

@Suppress("DEPRECATION")
@ExperimentalCoroutinesApi
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class DetailsFragment : Fragment(R.layout.fragment_details) {
    private val viewModel: DetailsViewModel by viewModels()
    private val args: DetailsFragmentArgs by navArgs()
    private val animeDetails get() = args.animeDetails
    private val desiredPosition: Int get() = args.desiredPosition
    private var binding: FragmentDetailsBinding? = null

    @Inject
    lateinit var downloadManager: DownloadManager

    private lateinit var title: String
    private var check by Delegates.notNull<Boolean>()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentDetailsBinding.bind(view)
        check = animeDetails.isFavourite
        observeViewModel()
        initViews()
    }

    private fun observeViewModel() {
        fetchAnimeInfo()
        observeListEntry()
        fetchEpisodeList()
        showLatestEpisodeReleaseTime()
    }

    private fun initViews() {
        animeDetails.let { animeInfo ->
            viewModel.passedAniListMedia.value = animeInfo

            binding?.apply {
                detailsPoster.load(
                    animeInfo.coverImage.extraLarge.ifEmpty { animeInfo.coverImage.large },
                ) { crossfade(true) }
                resultTitle.text = animeInfo.title.userPreferred
                detailsMeta.text = animeInfo.getMetaLine()
                setUpTopBar(animeInfo.title.userPreferred)
                title = animeInfo.title.userPreferred
                imageButton.setOnClickListener {
                    viewModel.reverseState.value = !viewModel.reverseState.value
                }
                collect(viewModel.reverseState) {
                    imageButton.load(if (it) R.drawable.ic_up_arrow else R.drawable.ic_down_arrow)
                }
                setType.setOnClickListener {
                    if (childFragmentManager.findFragmentByTag(ListEntrySheet.TAG) == null) {
                        ListEntrySheet().show(childFragmentManager, ListEntrySheet.TAG)
                    }
                }
            }
        }
    }

    /**
     * It fetches the anime info and displays it on the screen.
     */
    private fun fetchAnimeInfo() {
        collect(viewModel.media) { info ->
            if (info.idAniList == 0) return@collect
            binding?.apply {
                animeInfoLayout.synopsisExpand
                    .setHtmlText(info.description.removeSource())
                detailsMeta.text =
                    listOfNotNull(info.getMetaLine().ifEmpty { null }, info.status?.name)
                        .joinToString("  ·  ")

                /* Checking if the nextAiringEpisode is not null, if it is not null, then it will run
                the displayInDayDateTimeFormat function on it. */
                releaseTime.text =
                    info.nextAiringEpisode.takeIf {
                        it != null
                    }?.run(::displayInDayDateTimeFormat)

                animeInfoLayout.expandableText.visibility = VISIBLE

                resultEpisodesText.visibility = VISIBLE
                resultPlayMovie.visibility = GONE
                episodeListRecycler.visibility = VISIBLE
                createGenreChips(info.genres)
                binding?.releaseTime?.text =
                    info.nextAiringEpisode?.parseTime {
                        binding?.nextEpisodeContainer?.isVisible = it
                    }
            }
        }
    }

    /**
     * It takes a number of seconds since the epoch and returns a string in the format "Day, dd Month
     * yyyy, hh:mm a"
     *
     * @param seconds The number of seconds since January 1, 1970 00:00:00 UTC.
     * @return The date in the format of Day, Date Month Year, Hour:Minute AM/PM
     */
    private fun displayInDayDateTimeFormat(seconds: Int): String {
        val dateFormat = SimpleDateFormat("E, dd MMM yyyy, hh:mm a", Locale.getDefault())
        val date = Date(seconds * 1000L)
        return dateFormat.format(date)
    }

    /**
     * It creates a chip for each genre in the list.
     *
     * @param genres List<Genre> - The list of genres that we want to display.
     */
    private fun createGenreChips(genres: List<Genre>) {
        binding?.genreGroup?.apply {
            removeAllViews()
            genres.forEach { genre ->
                val chip = layoutInflater.inflate(R.layout.view_genre_chip, this, false) as Chip
                chip.text = genre.name
                addView(chip)
            }
        }
    }

    private fun toggleFavoriteStatus() {
        check = !check
        updateFavoriteIcon()
        val message =
            if (check) {
                "Anime added to Favorites"
            } else {
                "Anime removed from Favorites"
            }
        val snackbar = Snackbar.make(binding?.root!!, message, Snackbar.LENGTH_LONG)
        snackbar.setAction("Manage >") {
            val toFavoritesAction = DetailsFragmentDirections.toFavorites()
            findNavController().navigate(toFavoritesAction)
            snackbar.dismiss()
        }
        snackbar.show()
        viewModel.updateAnimeFavorite(added = check)
    }

    private fun updateFavoriteIcon() {
        binding?.detailsTopBar?.favoriteButton?.setImageResource(
            if (check) R.drawable.ic_favorite_complete else R.drawable.ic_favorite_uncomplete,
        )
    }

    /**
     * Back and favorite stay pinned above the page. In portrait the bar turns solid and shows
     * [title] as the art scrolls away, and the header stops collapsing at the bar.
     */
    private fun setUpTopBar(title: String) {
        val views = binding ?: return
        val bar = views.detailsTopBar
        bar.backButton.setOnClickListener { findNavController().navigateUp() }
        bar.favoriteButton.setOnClickListener { toggleFavoriteStatus() }
        bar.topBarTitle.text = title
        updateFavoriteIcon()

        val barHeight = resources.getDimensionPixelSize(R.dimen.details_top_bar_height)
        var statusBar = 0
        // The header stops collapsing at the bar, so the episode list never slides under it; when
        // a long show has episode-range tabs, they stay pinned just below the bar.
        fun pinHeaderBelowBar() {
            val header = views.collapsingHeader
            val tabs = views.chunkedEpisodeTab
            val pinnedTabs =
                if (tabs.isVisible && tabs.height > 0) {
                    val tabBounds = Rect().also { tabs.getDrawingRect(it) }
                    header.offsetDescendantRectToMyCoords(tabs, tabBounds)
                    header.height - tabBounds.top
                } else {
                    0
                }
            val minHeight = statusBar + barHeight + pinnedTabs
            if (header.minimumHeight != minHeight) header.minimumHeight = minHeight
        }
        // Listen on the root: CollapsingToolbarLayout consumes insets before its children see them.
        ViewCompat.setOnApplyWindowInsetsListener(views.root) { _, insets ->
            statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            bar.root.updatePadding(top = statusBar)
            bar.root.minimumHeight = statusBar + barHeight // minHeight counts the padding too
            pinHeaderBelowBar()
            insets
        }
        // Tabs appear, and the loading spinner goes, once episodes load.
        views.collapsingHeader.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> pinHeaderBelowBar() }

        val solid = ContextCompat.getColor(requireContext(), R.color.colorPrimary)
        bar.root.setBackgroundColor(Color.TRANSPARENT)
        val fadeDistance = resources.getDimensionPixelSize(R.dimen.details_top_bar_height) * 2
        views.appbar.addOnOffsetChangedListener { _, offset ->
            // Solid by the time the art's bottom edge reaches the bar, so text never shows through.
            val solidAt = views.detailsPoster.height - bar.root.height
            if (solidAt <= 0) return@addOnOffsetChangedListener
            val fade = ((-offset - (solidAt - fadeDistance)).toFloat() / fadeDistance).coerceIn(0f, 1f)
            bar.root.setBackgroundColor(ColorUtils.setAlphaComponent(solid, (fade * 255).toInt()))
            bar.topBarTitle.alpha = fade
        }
    }

    /** The My List button, sheet results, and refreshes after the player syncs an episode. */
    private fun observeListEntry() {
        collect(viewModel.listEntry) { entry -> showListButton(entry) }
        collect(viewModel.listEvents) { event ->
            val message =
                when (event) {
                    ListEvent.Saved -> R.string.my_list_saved
                    ListEvent.Removed -> R.string.my_list_removed
                    ListEvent.Failed -> R.string.my_list_failed
                }
            binding?.root?.let { Snackbar.make(it, message, Snackbar.LENGTH_SHORT).show() }
        }
        val seen = mutableSetOf<UUID>()
        val syncWork = WatchProgressWorker.uniqueName(animeDetails.idAniList)
        WorkManager.getInstance(requireContext())
            .getWorkInfosForUniqueWorkLiveData(syncWork)
            .observe(viewLifecycleOwner) { infos ->
                val synced = infos.filter { it.state == WorkInfo.State.SUCCEEDED && seen.add(it.id) }
                if (synced.any { it.outputData.getBoolean(WatchProgressWorker.KEY_UPDATED, false) }) {
                    viewModel.refreshListEntry()
                }
            }
    }

    private fun showListButton(entry: ListEntry?) {
        val button = binding?.setType ?: return
        if (entry == null || !entry.isOnList) {
            button.setText(R.string.my_list_add)
            button.setIconResource(R.drawable.ic_add_24)
            return
        }
        val status = getString(entry.status.labelRes())
        val finishedOrNotStarted = entry.status == MediaStatusAnimity.COMPLETED || entry.status == MediaStatusAnimity.PLANNING
        button.text =
            if (entry.progress > 0 && !finishedOrNotStarted) {
                getString(R.string.my_list_status_progress, status, entry.progress)
            } else {
                status
            }
        button.setIconResource(R.drawable.ic_check_24)
    }

    /**
     * It fetches the episode list from the view model and then populates the recycler view with the
     * episode list
     */
    @ExperimentalCoroutinesApi
    private fun fetchEpisodeList() {
        val viewPager = binding?.episodeListRecycler

        val adapter =
            EpisodeChunkAdapter(
                childFragmentManager,
                lifecycle,
                emptyList(),
                animeDetails,
                desiredPosition = args.desiredPosition,
            )
        viewPager?.adapter = adapter

        collect(viewModel.episodeList) { listOfEpisodeModel ->
            when (listOfEpisodeModel) {
                is EpisodeListUiState.Success -> {
                    adapter.setData(listOfEpisodeModel.episodeChunks)
                    // A single range ("1 - 12") needs no selector.
                    binding?.chunkedEpisodeTab?.isVisible = listOfEpisodeModel.chunkTitles.size > 1
                    if (binding?.chunkedEpisodeTab?.tabCount != listOfEpisodeModel.chunkTitles.size) {
                        TabLayoutMediator(
                            binding?.chunkedEpisodeTab!!,
                            viewPager!!,
                        ) { tab, position ->
                            tab.text = listOfEpisodeModel.chunkTitles[position]
                        }.attach()
                    }

                    val episodes = listOfEpisodeModel.episodeChunks.flatten()
                    keepHeaderOnScreen(episodes.isEmpty())
                    updateEpisodeNumber(episodes)
                    showLoading(false)
                    goToDesiredPosition(listOfEpisodeModel.episodeChunks)
                }

                is EpisodeListUiState.Error -> {
                    keepHeaderOnScreen(true)
                    showLoading(false)
                }

                is EpisodeListUiState.Loading -> {
                    keepHeaderOnScreen(true)
                    showLoading(true)
                }
            }
        }
    }

    private fun showLoading(show: Boolean) {
        binding?.apply {
            loading.isVisible = show
            episodeListRecycler.isVisible = show.not()
        }
    }

    private fun updateEpisodeNumber(episodes: List<EpisodeModel>) {
        binding?.resultEpisodesText?.apply {
            val none = episodes.isEmpty()
            val noSources = none && !viewModel.hasExtensions
            text =
                when {
                    noSources -> getString(R.string.no_extensions_installed)
                    none -> getString(R.string.no_streaming_episodes)
                    else -> getString(R.string.total_episodes, episodes.size.toString())
                }
            if (noSources) {
                setOnClickListener { findNavController().navigate(R.id.open_extensions) }
            } else {
                setOnClickListener(null)
                isClickable = false
            }
            // The empty message is a note, not a section heading.
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (none) 15f else 20f)
            alpha = if (none) 0.6f else 1f
        }
        binding?.imageButton?.isVisible = episodes.size > 1
        binding?.resultPlayMovie?.isVisible = episodes.size == 1
        if (episodes.size == 1) {
            binding?.resultPlayMovie?.setOnClickListener {
                it.playEpisode(episodes.first(), animeDetails)
            }
        }
    }

    /**
     * With no episode list below (loading, failed or empty) nothing under the header can scroll,
     * so a header dragged off screen could not be brought back and the page went blank. While
     * [noEpisodes], the header only scrolls until its bottom meets the bottom of the screen.
     */
    private fun keepHeaderOnScreen(noEpisodes: Boolean) {
        val header = binding?.collapsingHeader ?: return
        header.post {
            val screen = binding?.root?.height ?: return@post
            // exitUntilCollapsed keeps minimumHeight of the header visible.
            header.minimumHeight = if (noEpisodes) minOf(header.height, screen) else 0
        }
    }

    private var jumpedToDesiredEpisode = false

    /** Opens the tab holding episode [desiredPosition], once: later updates leave the tab alone. */
    private fun goToDesiredPosition(chunks: List<List<EpisodeModel>>) {
        if (desiredPosition == 0 || jumpedToDesiredEpisode) return
        val tab =
            chunks.indexOfFirst { chunk -> chunk.any { it.getEpisodeNumberOnly() == desiredPosition } }
        if (tab < 0) return
        jumpedToDesiredEpisode = true
        binding?.appbar?.setExpanded(false, true)
        binding?.chunkedEpisodeTab?.getTabAt(tab)?.select()
    }

    private fun showLatestEpisodeReleaseTime() {
        binding?.releaseTime?.text =
            animeDetails.nextAiringEpisode?.parseTime {
                binding?.nextEpisodeContainer?.isVisible = it
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // letting go of the resources to avoid memory leak.
        binding = null
    }
}

private fun String.removeSource(): String {
    val regex = Regex("\\(Source:.*\\)")
    var text = this
    text = regex.replace(text, "").trim()
    text = text.replace("\n$", "")
    return text
}

private fun MediaStatusAnimity.labelRes(): Int =
    when (this) {
        MediaStatusAnimity.WATCHING -> R.string.watching
        MediaStatusAnimity.PLANNING -> R.string.planning
        MediaStatusAnimity.COMPLETED -> R.string.completed
        MediaStatusAnimity.REPEATING -> R.string.rewatching
        MediaStatusAnimity.PAUSED -> R.string.paused
        MediaStatusAnimity.DROPPED -> R.string.dropped
        MediaStatusAnimity.NOTHING -> R.string.my_list_add
    }
