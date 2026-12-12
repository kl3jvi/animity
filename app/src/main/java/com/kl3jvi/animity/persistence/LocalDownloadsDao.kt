package com.kl3jvi.animity.persistence

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kl3jvi.animity.data.downloader.DownloadState
import com.kl3jvi.animity.data.model.ui_models.LocalAnime
import com.kl3jvi.animity.data.model.ui_models.LocalEpisode
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalDownloadsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(anime: LocalAnime)

    @Query(
        """
        SELECT a.id, a.title, a.coverImageUrl, COUNT(*) AS episodesCount
        FROM anime AS a
        INNER JOIN episodes AS e ON a.id = e.animeId
        GROUP BY a.id
        ORDER BY a.title COLLATE NOCASE
        """,
    )
    fun getAllAnime(): Flow<List<LocalAnime>>

    @Query("SELECT * FROM anime WHERE id = :animeId")
    suspend fun getAnimeById(animeId: Int): LocalAnime?
}

@Dao
interface LocalEpisodeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(episode: LocalEpisode)

    @Delete
    suspend fun delete(episode: LocalEpisode)

    @Query("SELECT * FROM episodes WHERE episodeUrl = :episodeUrl")
    suspend fun find(episodeUrl: String): LocalEpisode?

    @Query("SELECT * FROM episodes WHERE state = :state")
    suspend fun findByState(state: DownloadState): List<LocalEpisode>

    @Query("SELECT * FROM episodes WHERE animeId = :animeId AND episodeNumber = :number")
    suspend fun findEpisode(animeId: Int, number: String): List<LocalEpisode>

    @Query("SELECT * FROM episodes WHERE animeId = :animeId")
    fun getEpisodesForAnime(animeId: Int): Flow<List<LocalEpisode>>

    @Query("UPDATE episodes SET state = :downloaded WHERE episodeUrl = :episodeUrl")
    suspend fun updateEpisodeDownloadStatus(
        episodeUrl: String,
        downloaded: DownloadState,
    )
}
