package com.kl3jvi.animity.data.mapper

import com.kl3jvi.animity.domain.model.MediaFormat
import com.kl3jvi.animity.domain.model.MediaStatus
import com.kl3jvi.animity.domain.model.MediaType
import com.kl3jvi.animity.type.MediaFormat as ApolloMediaFormat
import com.kl3jvi.animity.type.MediaStatus as ApolloMediaStatus
import com.kl3jvi.animity.type.MediaType as ApolloMediaType

fun ApolloMediaType?.toDomain(): MediaType? = this?.name.toDomainEnum(MediaType.values())

fun ApolloMediaFormat?.toDomain(): MediaFormat? = this?.name.toDomainEnum(MediaFormat.values())

fun ApolloMediaStatus?.toDomain(): MediaStatus? = this?.name.toDomainEnum(MediaStatus.values())


private fun <T : Enum<T>> String?.toDomainEnum(values: Array<T>): T? {
    val wireName = this ?: return null
    val domainName = if (wireName == "UNKNOWN__") "UNKNOWN" else wireName
    return values.firstOrNull { it.name == domainName } ?: values.first { it.name == "UNKNOWN" }
}
