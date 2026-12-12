@file:Suppress("DEPRECATION")

package com.kl3jvi.animity.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.ExoDatabaseProvider
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.cronet.CronetDataSource
import androidx.media3.exoplayer.offline.DefaultDownloadIndex
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.scheduler.Requirements
import com.kl3jvi.animity.data.downloader.metadata
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Singleton
import org.chromium.net.CronetEngine

@Module
@InstallIn(SingletonComponent::class)
@OptIn(UnstableApi::class)
object ExoPlayerModule {
    @Provides
    @Singleton
    fun provideDownloadCache(
        @ApplicationContext context: Context,
        databaseProvider: ExoDatabaseProvider,
    ): SimpleCache {
        val cacheDirectory = context.getExternalFilesDir(null) ?: context.filesDir
        val cacheDir = File(cacheDirectory, "downloads")
        return SimpleCache(
            cacheDir,
            NoOpCacheEvictor(),
            databaseProvider
        )
    }

    @Provides
    @Singleton
    fun provideDatabaseProvider(
        @ApplicationContext context: Context,
    ): ExoDatabaseProvider {
        return ExoDatabaseProvider(context)
    }

    @Provides
    @Singleton
    fun provideDataSourceFactory(
        @ApplicationContext context: Context,
    ): DataSource.Factory {
        return CronetDataSource.Factory(
            CronetEngine.Builder(context).build(),
            Executors.newSingleThreadExecutor(),
        ).setUserAgent("Animity/1.0.0 (Linux;Android 11) ExoPlayerLib/2.14.1")
            .setConnectionTimeoutMs(10_000)
            .setReadTimeoutMs(10_000)
    }

    @Provides
    @Singleton
    fun provideCacheDataSource(
        simpleCache: SimpleCache,
        dataSource: DataSource.Factory,
    ): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(dataSource)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    @Provides
    @Singleton
    fun provideDownloadManager(
        @ApplicationContext context: Context,
        downloadCache: SimpleCache,
        databaseProvider: ExoDatabaseProvider,
        httpDataSource: DataSource.Factory,
    ): DownloadManager {
        val executor = Executors.newFixedThreadPool(3)
        return DownloadManager(context, DefaultDownloadIndex(databaseProvider)) { request ->
            val headers = request.metadata()?.headers.orEmpty()
            val upstream = ResolvingDataSource.Factory(httpDataSource) { spec ->
                spec.withAdditionalHeaders(headers)
            }
            val factory = CacheDataSource.Factory()
                .setCache(downloadCache)
                .setUpstreamDataSourceFactory(upstream)
            DefaultDownloaderFactory(factory, executor).createDownloader(request)
        }.apply {
            requirements = Requirements(Requirements.NETWORK or Requirements.DEVICE_STORAGE_NOT_LOW)
            maxParallelDownloads = 3
        }
    }

}
