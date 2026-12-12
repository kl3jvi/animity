package com.kl3jvi.animity.di

import com.kl3jvi.animity.utils.CustomDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher

@Module
@InstallIn(SingletonComponent::class)
object DispatcherModule {
    /**
     * Provide an IO dispatcher for coroutines.
     *
     * @return A CoroutineDispatcher
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Provides
    @Singleton
    fun provideIODispatcher(): CoroutineDispatcher = Dispatchers.IO.limitedParallelism(40)

    @Provides
    @Singleton
    @CustomDispatcher
    fun provideCustomDispatcher(): CoroutineDispatcher =
        ThreadPoolExecutor(
            0,
            Integer.MAX_VALUE,
            60L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue(),
        ).asCoroutineDispatcher()
}
