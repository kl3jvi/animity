package com.kl3jvi.animity.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ExtensionContractTest {
    @Test
    fun episodeUrlsRoundTripWithColonsInTheUrl() {
        val url = "https://site.example:8443/anime/x/1?a=b:c"
        val encoded = ExtensionSources.encode("example", url)
        assertEquals("example" to url, ExtensionSources.decode(encoded))
        assertFalse(ExtensionSources.owns(url))
        assertNull(ExtensionSources.decode("ext::https://x.example"))
    }

    @Test
    fun repositoryEntriesAreCheckedBeforeUse() {
        val good = RepoExtension("example", "Example", 2, 1, "en", "example.js", "A".repeat(64))
        val resolved = good.validated("https://r.example/index.json") { "https://r.example/$it" }
        assertEquals("https://r.example/example.js", resolved?.fileUrl)
        assertEquals("a".repeat(64), resolved?.sha256)

        assertNull(good.copy(id = "../evil").validated("r") { it })
        assertNull(good.copy(sha256 = "abc").validated("r") { it })
        assertNull(good.copy(version = 0).validated("r") { it })
        assertNull(good.copy(file = "ftp://x").validated("r") { null })
        assertFalse(resolved!!.copy(api = EXTENSION_API_VERSION + 1).isSupported)
    }
}
