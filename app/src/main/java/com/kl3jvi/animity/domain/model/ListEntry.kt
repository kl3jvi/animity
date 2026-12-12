package com.kl3jvi.animity.domain.model

import android.os.Parcelable
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.COMPLETED
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.NOTHING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.REPEATING
import com.kl3jvi.animity.domain.model.MediaStatusAnimity.WATCHING
import kotlinx.parcelize.Parcelize

/**
 * The viewer's AniList list entry for one anime.
 *
 * [score] is on AniList's 0–100 scale whatever format the user picked (0 means unscored).
 * [id] is 0 until AniList has created the entry.
 */
@Parcelize
data class ListEntry(
    val id: Int = 0,
    val status: MediaStatusAnimity = NOTHING,
    val progress: Int = 0,
    val score: Int = 0,
    val repeat: Int = 0,
    val startedAt: FuzzyDate? = null,
    val completedAt: FuzzyDate? = null,
) : Parcelable {
    val isOnList: Boolean get() = id != 0 && status != NOTHING
}

/**
 * What AniList should hold once the viewer has finished [episode], or null when it should not
 * change: AniList is already at or past that episode, or the anime is already Completed.
 *
 * - The first episode moves the anime to Watching (from Planning, Paused, Dropped or not on the
 *   list) and fills the start date.
 * - The last episode marks it Completed and fills the finish date; finishing a rewatch counts
 *   one more rewatch.
 * - A rewatch stays Rewatching until its last episode.
 */
fun ListEntry?.afterWatching(
    episode: Int,
    totalEpisodes: Int?,
    today: FuzzyDate,
): ListEntry? {
    val current = this ?: ListEntry()
    if (episode <= current.progress || current.status == COMPLETED) return null
    val rewatching = current.status == REPEATING
    val total = totalEpisodes?.takeIf { it > 0 }
    return when {
        total != null && episode >= total ->
            current.copy(
                status = COMPLETED,
                progress = total,
                repeat = if (rewatching) current.repeat + 1 else current.repeat,
                startedAt = current.startedAt ?: today,
                completedAt = current.completedAt ?: today,
            )

        rewatching -> current.copy(progress = episode)
        else ->
            current.copy(status = WATCHING, progress = episode, startedAt = current.startedAt ?: today)
    }
}

/**
 * Applies a manual edit from the My List sheet. Progress is kept within the episode count, and
 * Completed always means every episode; finishing a rewatch counts one more rewatch. The start
 * and finish dates are filled only when they are empty.
 */
fun ListEntry.edited(
    status: MediaStatusAnimity,
    progress: Int,
    score: Int,
    totalEpisodes: Int?,
    today: FuzzyDate,
): ListEntry {
    val total = totalEpisodes?.takeIf { it > 0 }
    val newProgress =
        if (status == COMPLETED && total != null) total else progress.coerceIn(0, total ?: Int.MAX_VALUE)
    return copy(
        status = status,
        progress = newProgress,
        score = score.coerceIn(0, 100),
        repeat = if (this.status == REPEATING && status == COMPLETED) repeat + 1 else repeat,
        startedAt = startedAt ?: today.takeIf { status == WATCHING || status == REPEATING },
        completedAt = completedAt ?: today.takeIf { status == COMPLETED },
    )
}
