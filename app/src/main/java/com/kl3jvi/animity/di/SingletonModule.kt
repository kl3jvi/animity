package com.kl3jvi.animity.di

import com.kl3jvi.animity.data.repository.DownloadRepositoryImpl
import com.kl3jvi.animity.data.repository.ListSyncRepositoryImpl
import com.kl3jvi.animity.data.repository.PersistenceRepositoryImpl
import com.kl3jvi.animity.data.repository.PlayerRepositoryImpl
import com.kl3jvi.animity.domain.repositories.DownloadRepository
import com.kl3jvi.animity.domain.repositories.ListSyncRepository
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.domain.repositories.PlayerRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SingletonModule {
    @Binds
    abstract fun bindPersistenceRepository(repository: PersistenceRepositoryImpl): PersistenceRepository

    @Binds
    abstract fun bindPlayerRepository(repository: PlayerRepositoryImpl): PlayerRepository

    @Binds
    abstract fun bindDownloadRepository(repository: DownloadRepositoryImpl): DownloadRepository

    @Binds
    abstract fun bindListSyncRepository(repository: ListSyncRepositoryImpl): ListSyncRepository
}
