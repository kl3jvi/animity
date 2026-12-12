package com.kl3jvi.animity.ui.activities.player

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.net.Uri
import android.net.ConnectivityManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.TrackSelectionView
import androidx.media3.ui.DefaultTrackNameProvider
import androidx.mediarouter.app.MediaRouteButton
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.kl3jvi.animity.R
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.analytics.logScreen
import com.kl3jvi.animity.databinding.AnimityPlayerBinding
import com.kl3jvi.animity.domain.model.MediaStatusAnimity
import com.kl3jvi.animity.domain.model.EpisodeLookup
import com.kl3jvi.animity.domain.model.PlaybackSource
import com.kl3jvi.animity.domain.model.SubtitleFormat
import com.kl3jvi.animity.settings.Settings
import com.kl3jvi.animity.workers.WatchProgressWorker
import dagger.hilt.android.AndroidEntryPoint
import io.animity.anime_player.playback.AnimityPlayerData
import io.animity.anime_player.playback.PlaybackType
import io.animity.anime_player.player.AnimityPlayer
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import io.animity.anime_player.R as PlayerR

@OptIn(UnstableApi::class)
@Suppress("DEPRECATION")
@ExperimentalCoroutinesApi
@AndroidEntryPoint
class PlayerActivity : AppCompatActivity(), Player.Listener {
    @Inject
    lateinit var settings: Settings

    @Inject
    lateinit var cacheDataSourceFactory: CacheDataSource.Factory

    @Inject
    lateinit var downloadCache: SimpleCache

    @Inject
    lateinit var analytics: Analytics

    private val viewModel: PlayerViewModel by viewModels()
    private lateinit var binding: AnimityPlayerBinding
    private lateinit var dataPassed: AnimityPlayerData
    private lateinit var localPlayer: ExoPlayer
    private var episodeCast: EpisodeCast? = null
    private var sources: List<PlaybackSource> = emptyList()
    private var activeSource: PlaybackSource? = null

    private val episodeUrl: String
        get() =
            when (val playback = dataPassed.playbackType) {
                is PlaybackType.Internet -> playback.remoteStream
                is PlaybackType.Local -> playback.localStream
            }

    private val aniListId: Int get() = dataPassed.animeId.toIntOrNull() ?: 0

    /** "Episode 5" → 5. Null for specials such as "Episode 5.5", which AniList does not count. */
    private val episode: Int?
        get() = dataPassed.episodeNumber.split(" ").lastOrNull()?.toIntOrNull()

    private var syncRequested = false

    // Each is logged once per player session (switching streams or players doesn't repeat them).
    private var playLogged = false
    private var completionLogged = false
    private var castLogged = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = AnimityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        dataPassed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(AnimityPlayer.ANIME_DATA, AnimityPlayerData::class.java)
        } else {
            intent.getParcelableExtra(AnimityPlayer.ANIME_DATA)
        } ?: error("Missing episode playback data")
        if (savedInstanceState == null) logScreen(analytics, "Player", "PlayerActivity")
        setupControls()
        localPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            .setTrackSelector(DefaultTrackSelector(this))
            .setSeekForwardIncrementMs(settings.seekForwardTime)
            .setSeekBackIncrementMs(settings.seekBackwardTime)
            .build()
        showPlayer(localPlayer)
        loadEpisode()
        trackWatchProgress()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!settings.pipEnabled || episodeCast?.isCasting == true || localPlayer.currentMediaItem == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            enterPictureInPictureMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) analytics.pipStart(aniListId)
    }

    private fun setupControls() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.videoView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        with(binding.videoView) {
            subtitleView?.applyPlaybackCaptionStyle()
            findViewById<TextView>(R.id.video_title).text = dataPassed.episodeTitle
            findViewById<TextView>(R.id.video_description).text = dataPassed.episodeNumber
            findViewById<View>(R.id.exit_video_player).setOnClickListener { finish() }
            findViewById<ImageButton>(R.id.playback_settings_button).setOnClickListener { showPlaybackOptions() }
        }
    }

    private fun showPlayer(player: Player) {
        binding.videoView.player?.removeListener(this)
        binding.videoView.player = player
        binding.videoView.findViewById<View>(R.id.playback_settings_button).isEnabled =
            player === localPlayer || activeSource?.subtitles?.isNotEmpty() == true
        player.addListener(this)
        if (player !== localPlayer && !castLogged) {
            castLogged = true
            analytics.castStart(aniListId)
        }
    }

    private fun showPlaybackOptions() {
        val cast = episodeCast?.takeIf { it.isCasting }
        if (cast != null) {
            showCastSubtitles(cast)
            return
        }
        val options = buildList {
            val names = DefaultTrackNameProvider(resources)
            for ((type, title) in listOf(
                C.TRACK_TYPE_AUDIO to R.string.playback_audio,
                C.TRACK_TYPE_TEXT to R.string.playback_subtitles,
                C.TRACK_TYPE_VIDEO to PlayerR.string.select_quality,
            )) {
                if (!localPlayer.currentTracks.supports(type)) continue
                val selected = localPlayer.currentTracks.selectedFormat(type)
                val detail = selected?.let { it.label ?: names.getTrackName(it) }
                    ?: getString(R.string.playback_subtitles_off).takeIf { type == C.TRACK_TYPE_TEXT }
                add(PlaybackOption(getString(title), detail) { showTrackSelection(title, type) })
            }
            if (sources.size > 1) {
                add(PlaybackOption(getString(R.string.playback_source), activeSource?.displayLabel()) {
                    showStreamChooser(activeSource) {
                        preparePlayer(it, localPlayer.currentPosition, localPlayer.playWhenReady)
                    }
                })
            }
        }
        if (options.isEmpty()) return
        val dialog = MaterialAlertDialogBuilder(this)
        dialog
            .setTitle(R.string.playback_settings)
            .setAdapter(PlaybackOptionAdapter(dialog.context, options)) { _, index -> options[index].onClick() }
            .show()
    }

    private fun showTrackSelection(title: Int, type: Int) {
        val trackNames = DefaultTrackNameProvider(resources)
        val dialog = MaterialAlertDialogBuilder(this)
        val groups = localPlayer.currentTracks.groups.filter { it.type == type }
        val parameters = localPlayer.trackSelectionParameters
        val selection = TrackSelectionView(dialog.context).apply {
            setShowDisableOption(type == C.TRACK_TYPE_TEXT)
            setTrackNameProvider { it.label ?: trackNames.getTrackName(it) }
            init(groups, type in parameters.disabledTrackTypes, parameters.overrides, null, null)
        }
        dialog.setTitle(title)
            .setView(ScrollView(dialog.context).apply { addView(selection) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                localPlayer.trackSelectionParameters = localPlayer.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(type, selection.isDisabled)
                    .clearOverridesOfType(type)
                    .apply { selection.overrides.values.forEach(::addOverride) }
                    .build()
            }
            .show()
    }

    private fun showCastSubtitles(cast: EpisodeCast) {
        val subtitles = cast.subtitleChoices
        if (subtitles.isEmpty()) return
        val labels = listOf(getString(R.string.playback_subtitles_off)) + subtitles.map { it.label }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.playback_subtitles)
            .setSingleChoiceItems(labels.toTypedArray(), (cast.subtitleIndex ?: -1) + 1) { dialog, index ->
                cast.selectSubtitle((index - 1).takeIf { it >= 0 })
                dialog.dismiss()
            }
            .show()
    }

    private fun loadEpisode() = lifecycleScope.launch {
        val savedPosition = viewModel.getPlaybackPosition(episodeUrl)
        if (dataPassed.playbackType is PlaybackType.Local) {
            preparePlayer(PlaybackSource("", episodeUrl), savedPosition)
            return@launch
        }
        val lookup = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EPISODE_LOOKUP, EpisodeLookup::class.java)
        } else {
            intent.getParcelableExtra(EPISODE_LOOKUP)
        }
        var playbackOffered = false
        viewModel.episodeSources(episodeUrl, lookup).catch { emit(emptyList()) }.collect { available ->
            if (available.isEmpty()) return@collect
            sources = available
            if (playbackOffered) return@collect
            playbackOffered = true
            if (available.size == 1) {
                preparePlayer(available.single(), savedPosition)
            } else {
                showStreamChooser(null) { preparePlayer(it, savedPosition) }
            }
        }
        if (!playbackOffered) showErrorMessage(getString(R.string.stream_unavailable))
    }

    private fun showStreamChooser(current: PlaybackSource?, onSelected: (PlaybackSource) -> Unit) {
        val choices = sources
        val labels = choices.playerChoices().keys.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(PlayerR.string.choose_stream)
            .setSingleChoiceItems(labels, choices.indexOf(current).coerceAtLeast(0)) { dialog, index ->
                if (choices[index] != current) onSelected(choices[index])
                dialog.dismiss()
            }
            .setOnCancelListener { if (current == null) onSelected(choices.first()) }
            .show()
    }

    private fun preparePlayer(source: PlaybackSource, savedPosition: Long, playWhenReady: Boolean = true) {
        activeSource = source
        episodeCast?.release()
        episodeCast = null
        val metadata = MediaMetadata.Builder()
            .setTitle(dataPassed.episodeTitle)
            .setSubtitle(dataPassed.episodeNumber)
            .setArtworkUri(dataPassed.episodeThumb.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .build()
        val item = MediaItem.Builder().setUri(source.url).setMediaMetadata(metadata)
            .setSubtitleConfigurations(source.subtitles.mapIndexed { index, subtitle -> subtitle.media3Configuration(index) })
            .build()
        val mediaSource = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory(source))
            .createMediaSource(item)
        localPlayer.setMediaSource(mediaSource, savedPosition)
        localPlayer.prepare()
        localPlayer.playWhenReady = playWhenReady
        if (!playLogged) {
            playLogged = true
            analytics.playEpisode(aniListId, episode, offline = dataPassed.playbackType is PlaybackType.Local)
        }

        if (dataPassed.playbackType is PlaybackType.Internet && castMimeType(source.url) != null) {
            episodeCast = EpisodeCast(
                button = binding.videoView.findViewById<MediaRouteButton>(R.id.exo_cast),
                localPlayer = localPlayer,
                source = source,
                scope = lifecycleScope,
                seekBackMs = settings.seekBackwardTime,
                seekForwardMs = settings.seekForwardTime,
                onPlayerChanged = ::showPlayer,
                onFinished = ::syncWatched,
                onError = { Snackbar.make(binding.root, R.string.cast_playback_failed, Snackbar.LENGTH_LONG).show() },
            ).also { it.initialize() }
        }
    }

    override fun onPause() {
        super.onPause()
        saveProgress()
    }

    override fun onDestroy() {
        binding.videoView.player?.removeListener(this)
        binding.videoView.player = null
        episodeCast?.release()
        localPlayer.release()
        super.onDestroy()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) syncWatched()
    }

    override fun onPlayerError(error: PlaybackException) {
        showErrorMessage(getString(R.string.stream_unavailable))
    }

    /**
     * Save the active player's position and mark the episode watched past [WATCHED_FRACTION].
     */
    private fun trackWatchProgress() {
        var ticks = 0
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(1_000)
                    val player = binding.videoView.player ?: continue
                    val duration = currentDuration() ?: continue
                    if (++ticks % SAVE_EVERY_SECONDS == 0) saveProgress()
                    if (player.currentPosition >= duration * WATCHED_FRACTION) syncWatched()
                }
            }
        }
    }

    private fun currentDuration(): Long? =
        binding.videoView.player?.duration?.takeIf { it > 0 && episodeCast?.hasCurrentMedia != false }

    private fun saveProgress() {
        val player = binding.videoView.player ?: return
        val duration = currentDuration() ?: return
        viewModel.saveProgress(episodeUrl, aniListId, player.currentPosition, duration)
    }

    private fun syncWatched() {
        if (!completionLogged) {
            completionLogged = true
            analytics.episodeComplete(aniListId, episode)
        }
        val episode = episode ?: return
        if (syncRequested || aniListId == 0 || !settings.syncWatchProgress) return
        syncRequested = true
        val requestId = WatchProgressWorker.enqueue(this, aniListId, episode)
        WorkManager.getInstance(this).getWorkInfoByIdLiveData(requestId).observe(this) { info ->
            val output = info?.outputData
            when {
                info == null -> Unit
                info.state == WorkInfo.State.SUCCEEDED && output!!.getBoolean(WatchProgressWorker.KEY_UPDATED, false) -> {
                    val status = output.getString(WatchProgressWorker.KEY_STATUS)
                    val message =
                        if (status == MediaStatusAnimity.COMPLETED.name) {
                            getString(R.string.sync_marked_completed)
                        } else {
                            getString(R.string.sync_marked_watched, episode)
                        }
                    showSyncMessage(message)
                }
                // Still waiting for a connection a few seconds later: say it will happen later.
                info.state == WorkInfo.State.ENQUEUED && info.runAttemptCount == 0 && !isOnline() ->
                    showSyncMessage(getString(R.string.sync_waiting_offline))
            }
        }
    }

    private fun isOnline(): Boolean {
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return false
        return connectivity.activeNetworkInfo?.isConnected == true
    }

    private fun showSyncMessage(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }

    private fun dataSourceFactory(source: PlaybackSource): DataSource.Factory {
        if (dataPassed.playbackType is PlaybackType.Local) {
            return CacheDataSource.Factory().setCache(downloadCache).setCacheWriteDataSinkFactory(null)
        }
        val remote = ResolvingDataSource.Factory(cacheDataSourceFactory) { request ->
            request.withAdditionalHeaders(source.headers)
        }
        val assUrls = source.subtitles.filter { it.format == SubtitleFormat.ASS }.map { it.url }.toSet()
        return if (assUrls.isEmpty()) remote else DataSource.Factory {
            AssSubtitleDataSource(remote.createDataSource(), assUrls)
        }
    }

    private fun showErrorMessage(string: String) {
        binding.root.showPlaybackMessage(string, intent.getStringExtra(OFFICIAL_EPISODE_URL))
    }
}

private const val SAVE_EVERY_SECONDS = 10
