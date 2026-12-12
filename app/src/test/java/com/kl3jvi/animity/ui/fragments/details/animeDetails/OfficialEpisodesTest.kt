package com.kl3jvi.animity.ui.fragments.details.animeDetails

import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.Episodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfficialEpisodesTest {
    private val first = Episodes("Episode 1 - Arrival", url = "https://example.org/one")
    private val tenth = Episodes("Series Title Episode 10 - Return", url = "https://example.org/ten")

    @Test
    fun unavailableProviderUsesValidOfficialLinksInEpisodeOrder() {
        val listings = listOf(tenth, first, first, Episodes("Missing"), Episodes(url = "file:///local"))
        val result = episodesWithOfficialLinks(emptyList(), listings)
        assertEquals(listOf(first.url, tenth.url), result.map { it.officialUrl })
        assertEquals(listOf("Episode 1", "Episode 10"), result.map { it.episodeNumber })
        assertEquals("Arrival", result.first().episodeName)
        assertEquals("", result.first().episodeUrl)
    }

    @Test
    fun providerEpisodesKeepTheirStreamAndMatchOfficialLinksByNumber() {
        val provider = listOf("1", "2", "10").map { EpisodeModel(episodeNumber = "Episode $it", episodeUrl = "/$it") }
        val result = episodesWithOfficialLinks(provider, listOf(tenth, first))
        assertEquals(provider.map { it.episodeUrl }, result.map { it.episodeUrl })
        assertEquals(first.url, result[0].officialUrl)
        assertNull(result[1].officialUrl)
        assertEquals(tenth.url, result[2].officialUrl)
    }
}
