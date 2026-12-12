package com.kl3jvi.animity.data.repository

import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.insertSeparators
import com.kl3jvi.animity.data.enums.PagingDataItem
import com.kl3jvi.animity.data.mapper.sectionTitle
import com.kl3jvi.animity.data.network.anilist_service.AniListGraphQlClient
import com.kl3jvi.animity.data.paging.NotificationPagingSource
import com.kl3jvi.animity.data.paging.aniListPagingConfig
import com.kl3jvi.animity.domain.repositories.NotificationsRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class NotificationsRepositoryImpl
@Inject
constructor(
    private val aniListGraphQlClient: AniListGraphQlClient,
    private val ioDispatcher: CoroutineDispatcher,
) : NotificationsRepository {
    override fun getNotifications(): Flow<PagingData<PagingDataItem>> {
        return Pager(
            config = aniListPagingConfig(pageSize = 20),
            pagingSourceFactory = { NotificationPagingSource(aniListGraphQlClient) },
        ).flow.map { pagingData ->
            pagingData.insertSeparators { before, after ->
                val next = after as? PagingDataItem.NotificationItem ?: return@insertSeparators null
                val previous = before as? PagingDataItem.NotificationItem
                val title = next.notification.sectionTitle()
                if (previous?.notification?.sectionTitle() == title) {
                    null
                } else {
                    PagingDataItem.HeaderItem(title)
                }
            }
        }.flowOn(ioDispatcher)
    }
}
