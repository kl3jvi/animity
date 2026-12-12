package com.kl3jvi.animity.di

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kl3jvi.animity.BuildConfig
import com.kl3jvi.animity.persistence.AppDatabase
import com.kl3jvi.animity.persistence.EpisodeDao
import com.kl3jvi.animity.persistence.LocalDownloadsDao
import com.kl3jvi.animity.persistence.LocalEpisodeDao
import com.kl3jvi.animity.settings.Settings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val MIGRATION_9_10 =
    object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_EpisodeEntity_aniListId` ON `EpisodeEntity` (`aniListId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_episodes_animeId` ON `episodes` (`animeId`)",
            )
        }
    }

@InstallIn(SingletonComponent::class)
@Module
object PersistenceModule {
    private const val DATABASE_NAME = "anime_database"
    private const val SHARED_PREFERENCES_NAME = BuildConfig.APPLICATION_ID + ".LocalStorage"

    @Provides
    @Singleton
    fun provideAppDatabase(application: Application): AppDatabase =
        Room
            .databaseBuilder(application, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(MIGRATION_9_10)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    @Singleton
    fun providesEpisodeDao(appDatabase: AppDatabase): EpisodeDao = appDatabase.episodeDao()

    @Provides
    @Singleton
    fun provideLocalEpisodeDao(appDatabase: AppDatabase): LocalEpisodeDao = appDatabase.localEpisodeDao()

    @Provides
    @Singleton
    fun provideLocalAnimeDao(appDatabase: AppDatabase): LocalDownloadsDao = appDatabase.localAnimeDao()

    @Singleton
    @Provides
    fun provideSharedPreference(
        @ApplicationContext context: Context,
    ): SharedPreferences = context.getSharedPreferences(SHARED_PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Singleton
    @Provides
    fun provideSettings(
        @ApplicationContext context: Context,
        preferences: SharedPreferences,
    ) = Settings(context, preferences)
}
