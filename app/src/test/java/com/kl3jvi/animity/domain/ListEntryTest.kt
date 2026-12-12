package com.kl3jvi.animity.domain

import com.kl3jvi.animity.domain.model.FuzzyDate
import com.kl3jvi.animity.domain.model.ListEntry
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.COMPLETED
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.PAUSED
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.PLANNING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.REPEATING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.WATCHING
import com.kl3jvi.animity.domain.model.afterWatching
import com.kl3jvi.animity.domain.model.edited
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListEntryTest {
    private val today = FuzzyDate(2026, 12, 12)
    private val earlier = FuzzyDate(2026, 1, 5)

    @Test
    fun first_episode_of_an_anime_not_on_the_list_starts_watching() {
        val entry = null.afterWatching(episode = 1, totalEpisodes = 12, today = today)

        assertEquals(ListEntry(status = WATCHING, progress = 1, startedAt = today), entry)
    }

    @Test
    fun watching_a_planned_or_paused_anime_moves_it_to_watching_and_keeps_its_start_date() {
        val planned = ListEntry(id = 7, status = PLANNING)
        val paused = ListEntry(id = 7, status = PAUSED, progress = 4, startedAt = earlier)

        assertEquals(
            ListEntry(id = 7, status = WATCHING, progress = 1, startedAt = today),
            planned.afterWatching(1, 12, today),
        )
        assertEquals(
            ListEntry(id = 7, status = WATCHING, progress = 5, startedAt = earlier),
            paused.afterWatching(5, 12, today),
        )
    }

    @Test
    fun last_episode_completes_and_fills_the_finish_date() {
        val watching = ListEntry(id = 7, status = WATCHING, progress = 11, startedAt = earlier)

        assertEquals(
            watching.copy(status = COMPLETED, progress = 12, completedAt = today),
            watching.afterWatching(12, 12, today),
        )
    }

    @Test
    fun finishing_a_rewatch_counts_one_more_rewatch_and_keeps_the_first_finish_date() {
        val rewatch =
            ListEntry(
                id = 7,
                status = REPEATING,
                progress = 11,
                repeat = 1,
                startedAt = earlier,
                completedAt = earlier,
            )

        assertEquals(
            rewatch.copy(progress = 5),
            rewatch.copy(progress = 4).afterWatching(5, 12, today),
        )
        assertEquals(
            rewatch.copy(status = COMPLETED, progress = 12, repeat = 2),
            rewatch.afterWatching(12, 12, today),
        )
    }

    @Test
    fun never_moves_progress_backwards_or_reopens_a_completed_anime() {
        assertNull(ListEntry(id = 7, status = WATCHING, progress = 6).afterWatching(3, 12, today))
        assertNull(ListEntry(id = 7, status = WATCHING, progress = 6).afterWatching(6, 12, today))
        assertNull(ListEntry(id = 7, status = COMPLETED, progress = 0).afterWatching(3, 12, today))
    }

    @Test
    fun unknown_episode_count_never_completes() {
        val longRunning = ListEntry(id = 7, status = WATCHING, progress = 1100)
        val entry = longRunning.afterWatching(1101, null, today)

        assertEquals(WATCHING, entry?.status)
        assertEquals(1101, entry?.progress)
    }

    @Test
    fun edit_to_completed_fills_every_episode_and_the_finish_date() {
        val watching = ListEntry(id = 7, status = WATCHING, progress = 3, startedAt = earlier)

        assertEquals(
            watching.copy(status = COMPLETED, progress = 12, score = 85, completedAt = today),
            watching.edited(COMPLETED, 3, 85, 12, today),
        )
    }

    @Test
    fun edit_keeps_progress_within_the_episode_count_and_score_within_range() {
        val entry = ListEntry(id = 7, status = WATCHING).edited(WATCHING, 40, 150, 12, today)

        assertEquals(12, entry.progress)
        assertEquals(100, entry.score)
    }

    @Test
    fun edit_to_planning_fills_no_dates() {
        val entry = ListEntry().edited(PLANNING, 0, 0, 12, today)

        assertNull(entry.startedAt)
        assertNull(entry.completedAt)
    }
}
