package com.kl3jvi.animity.data.network.kitsu

import kotlinx.serialization.Serializable
import org.intellij.lang.annotations.Language

fun episodeListFromKitsu(mediaId: Int): String {
    @Language("GraphQL")
    val query = """query {
  lookupMapping(externalId: $mediaId, externalSite: ANILIST_ANIME) {
    __typename
    ... on Anime {
      id
      episodes(first: 2000) {
        nodes {
          number
          titles {
            canonical
          }
          description
          thumbnail {
            original {
              url
            }
          }
        }
      }
    }
  }
}"""
    return query
}

@Serializable
data class KitsuResponse(
    val data: Data? = null,
) {
    @Serializable
    data class Data(
        val lookupMapping: LookupMapping? = null,
    )

    @Serializable
    data class LookupMapping(
        val id: String? = null,
        val episodes: Episodes? = null,
    )

    @Serializable
    data class Episodes(
        val nodes: List<Node?>? = null,
    )

    @Serializable
    data class Node(
        val number: Int? = null,
        val titles: Titles? = null,
        val description: Description? = null,
        val thumbnail: Thumbnail? = null,
    )

    @Serializable
    data class Description(
        val en: String? = null,
    )

    @Serializable
    data class Thumbnail(
        val original: Original? = null,
    )

    @Serializable
    data class Original(
        val url: String? = null,
    )

    @Serializable
    data class Titles(
        val canonical: String? = null,
    )
}
