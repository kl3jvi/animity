package com.kl3jvi.animity.extensions

/**
 * Extension API version this app runs. An extension built for another version is listed but
 * cannot be installed.
 */
const val EXTENSION_API_VERSION = 1

/**
 * A repository's index: a JSON file at the URL the user adds.
 *
 * ```json
 * { "name": "Example", "extensions": [
 *   { "id": "example", "name": "Example", "version": 1, "api": 1, "lang": "en",
 *     "file": "example.js", "sha256": "<hex of example.js>" } ] }
 * ```
 * `file` is resolved against the index URL. Fields are nullable because the JSON is untrusted;
 * [RepoExtension.validated] checks them.
 */
data class RepoIndex(
    val name: String? = null,
    val extensions: List<RepoExtension>? = null,
)

data class RepoExtension(
    val id: String? = null,
    val name: String? = null,
    val version: Int? = null,
    val api: Int? = null,
    val lang: String? = null,
    val file: String? = null,
    val sha256: String? = null,
)

/** An extension as listed by a repository, checked and with its file URL resolved. */
data class AvailableExtension(
    val id: String,
    val name: String,
    val version: Int,
    val api: Int,
    val lang: String?,
    val fileUrl: String,
    val sha256: String,
    val repoUrl: String,
) {
    val isSupported: Boolean get() = api == EXTENSION_API_VERSION
}

/** An extension whose script is saved on the phone. */
data class InstalledExtension(
    val id: String,
    val name: String,
    val version: Int,
    val lang: String?,
    val repoUrl: String,
)

data class RepoState(
    val url: String,
    val name: String?,
    val extensions: List<AvailableExtension>,
    val error: String? = null,
)

data class ExtensionsState(
    val repos: List<RepoState> = emptyList(),
    val installed: List<InstalledExtension> = emptyList(),
)

private val idPattern = Regex("[a-z0-9_.]{1,64}")
private val sha256Pattern = Regex("[0-9a-f]{64}")

/** Null when a field is missing or malformed. */
internal fun RepoExtension.validated(repoUrl: String, resolve: (String) -> String?): AvailableExtension? {
    val id = id?.takeIf(idPattern::matches) ?: return null
    val name = name?.trim()?.take(60)?.takeIf(String::isNotEmpty) ?: return null
    val version = version?.takeIf { it > 0 } ?: return null
    val api = api ?: return null
    val fileUrl = file?.let(resolve) ?: return null
    val sha256 = sha256?.lowercase()?.takeIf(sha256Pattern::matches) ?: return null
    return AvailableExtension(id, name, version, api, lang?.take(10), fileUrl, sha256, repoUrl)
}
