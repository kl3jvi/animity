package com.kl3jvi.animity.data.paging

import androidx.paging.PagingConfig

fun aniListPagingConfig(pageSize: Int): PagingConfig =
    PagingConfig(
        pageSize = pageSize,
        initialLoadSize = pageSize,
        enablePlaceholders = false,
    )
