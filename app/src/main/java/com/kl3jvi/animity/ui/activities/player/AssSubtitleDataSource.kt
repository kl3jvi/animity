package com.kl3jvi.animity.ui.activities.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceInputStream
import androidx.media3.datasource.DataSpec
import com.kl3jvi.animity.domain.model.SubtitleFormat
import java.io.IOException
import okio.buffer
import okio.source

@OptIn(UnstableApi::class)
internal class AssSubtitleDataSource(
    private val upstream: DataSource,
    private val assUrls: Set<String>,
) : DataSource by upstream {
    private var converted: ByteArrayDataSource? = null

    override fun open(dataSpec: DataSpec): Long {
        if (dataSpec.uri.toString() !in assUrls) return upstream.open(dataSpec)
        val fullRequest = dataSpec.buildUpon().setPosition(0).setLength(C.LENGTH_UNSET.toLong()).build()
        val subtitle = DataSourceInputStream(upstream, fullRequest).source().buffer().use {
            if (it.request(MAX_SUBTITLE_BYTES + 1)) throw IOException("Subtitle is too large")
            it.readUtf8()
        }
        return ByteArrayDataSource(toWebVtt(subtitle, SubtitleFormat.ASS).encodeToByteArray())
            .also { converted = it }
            .open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        (converted ?: upstream).read(buffer, offset, length)

    override fun getUri(): Uri? = (converted ?: upstream).uri

    override fun close() {
        val dataSource = converted ?: upstream
        converted = null
        dataSource.close()
    }
}
