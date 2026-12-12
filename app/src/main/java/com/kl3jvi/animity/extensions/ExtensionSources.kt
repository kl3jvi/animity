package com.kl3jvi.animity.extensions

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.kl3jvi.animity.data.model.ui_models.EpisodeModel
import com.kl3jvi.animity.domain.model.PlaybackEdition
import com.kl3jvi.animity.domain.model.PlaybackSource
import javax.inject.Inject
import javax.inject.Singleton

/** What an extension's `episodes(media)` receives. */
data class ExtensionMedia(
    val anilistId: Int,
    val titles: List<String>,
    val year: Int?,
)

/**
 * Installed extensions as episode and stream providers. Their episode URLs are stored as
 * `ext:<id>:<url>`, so playback, progress and downloads know which extension to ask again.
 */
@Singleton
class ExtensionSources
@Inject
constructor(
    private val manager: ExtensionManager,
    private val runtime: ExtensionRuntime,
) {
    private val gson = Gson()

    val installed: List<InstalledExtension> get() = manager.installed

    suspend fun episodes(extension: InstalledExtension, media: ExtensionMedia): List<EpisodeModel> {
        val json = runtime.call(extension.id, "episodes", media)
        val items: List<EpisodeDto>? = gson.fromJson(json, episodeList)
        return items.orEmpty().take(MAX_EPISODES).mapNotNull { item ->
            val url = item.url?.let(ExtensionHttp::parse) ?: return@mapNotNull null
            val number = item.number?.trim()?.takeIf(String::isNotEmpty)?.take(20) ?: return@mapNotNull null
            EpisodeModel(
                episodeName = item.title?.trim()?.take(200).orEmpty(),
                episodeNumber = "Episode $number",
                episodeUrl = encode(extension.id, url.toString()),
                thumb = item.thumbnail?.let(ExtensionHttp::parse)?.toString().orEmpty(),
            )
        }
    }

    /** Streams for an `ext:` episode URL; empty when its extension is gone. */
    suspend fun sources(episodeUrl: String): List<PlaybackSource> {
        val (id, url) = decode(episodeUrl) ?: return emptyList()
        val extension = installed.firstOrNull { it.id == id } ?: return emptyList()
        val json = runtime.call(id, "sources", url)
        val items: List<SourceDto>? = gson.fromJson(json, sourceList)
        return items.orEmpty().take(MAX_SOURCES).mapNotNull { item ->
            val streamUrl = item.url?.let(ExtensionHttp::parse) ?: return@mapNotNull null
            PlaybackSource(
                label = item.label?.trim()?.take(60)?.takeIf(String::isNotEmpty) ?: extension.name,
                url = streamUrl.toString(),
                headers = item.headers.orEmpty().filterKeys { it.isNotBlank() },
                subtitles = item.subtitles.orEmpty().mapNotNull { subtitle ->
                    providerSubtitle(
                        streamUrl, subtitle.url, subtitle.label, subtitle.lang, subtitle.format,
                        isDefault = subtitle.default == true, isForced = subtitle.forced == true,
                    )
                },
                edition = when (item.edition?.lowercase()) {
                    "sub" -> PlaybackEdition.SUB
                    "dub" -> PlaybackEdition.DUB
                    "raw" -> PlaybackEdition.RAW
                    else -> null
                },
                provider = extension.name,
            )
        }
    }

    private data class EpisodeDto(val number: String?, val title: String?, val url: String?, val thumbnail: String?)

    private data class SourceDto(
        val label: String?,
        val url: String?,
        val headers: Map<String, String>?,
        val subtitles: List<SubtitleDto>?,
        val edition: String?,
    )

    private data class SubtitleDto(
        val url: String?,
        val label: String?,
        val lang: String?,
        val format: String?,
        val default: Boolean?,
        val forced: Boolean?,
    )

    companion object {
        private const val PREFIX = "ext:"
        private const val MAX_EPISODES = 5_000
        private const val MAX_SOURCES = 50
        private val episodeList = object : TypeToken<List<EpisodeDto>>() {}.type
        private val sourceList = object : TypeToken<List<SourceDto>>() {}.type

        fun owns(episodeUrl: String) = episodeUrl.startsWith(PREFIX)

        fun encode(id: String, url: String) = "$PREFIX$id:$url"

        fun decode(episodeUrl: String): Pair<String, String>? {
            if (!owns(episodeUrl)) return null
            val rest = episodeUrl.removePrefix(PREFIX)
            val id = rest.substringBefore(':', "").takeIf(String::isNotEmpty) ?: return null
            return id to rest.substringAfter(':')
        }
    }
}
