package com.kl3jvi.animity.data.repository

import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.EpisodeLookup
import com.kl3jvi.animity.domain.model.PlaybackSource
import com.kl3jvi.animity.extensions.ExtensionSources
import com.kl3jvi.animity.extensions.InstalledExtension
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerRepositorySourcesTest {
    private val first = InstalledExtension("first", "First", 1, "en", "https://r.example/index.json")
    private val second = InstalledExtension("second", "Second", 1, "en", "https://r.example/index.json")
    private val broken = InstalledExtension("broken", "Broken", 1, "en", "https://r.example/index.json")

    @Test
    fun offersPrimaryPlaybackThenMatchingSourcesFromOtherExtensions() = runTest {
        val episode = ExtensionSources.encode("first", "https://first.example/ep/2.5")
        val other = ExtensionSources.encode("second", "https://second.example/other")
        val matching = ExtensionSources.encode("second", "https://second.example/matching")
        val extensions = mockk<ExtensionSources> {
            every { installed } returns listOf(first, second, broken)
            coEvery { sources(episode) } returns listOf(PlaybackSource("First", "https://cdn.example/primary.m3u8"))
            coEvery { episodes(second, any()) } returns listOf(
                EpisodeModel(episodeNumber = "Episode 2", episodeUrl = other),
                EpisodeModel(episodeNumber = "episode 2.50", episodeUrl = matching),
            )
            coEvery { sources(matching) } returns listOf(PlaybackSource("Second", "https://cdn.example/alternative.m3u8"))
            coEvery { episodes(broken, any()) } throws IOException("Extension unavailable")
        }
        val repository = PlayerRepositoryImpl(mockk(), StandardTestDispatcher(testScheduler), extensions)

        val results = repository.getPlaybackSources(
            emptyMap(), episode, EpisodeLookup(1, listOf("Example"), 2026, "Episode 2.5"),
        ).toList()

        assertEquals(listOf("First"), results.first().map { it.provider })
        assertEquals(listOf("First", "Second"), results.last().map { it.provider })
        coVerify(exactly = 0) { extensions.sources(other) }
    }

    @Test
    fun episodeFromARemovedExtensionHasNoSources() = runTest {
        val extensions = mockk<ExtensionSources> { every { installed } returns listOf(second) }
        val repository = PlayerRepositoryImpl(mockk(), StandardTestDispatcher(testScheduler), extensions)

        val results = repository.getPlaybackSources(emptyMap(), ExtensionSources.encode("first", "https://x.example/1"), null).toList()

        assertEquals(listOf(emptyList<PlaybackSource>()), results)
    }
}
