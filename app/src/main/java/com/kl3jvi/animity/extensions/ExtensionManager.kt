package com.kl3jvi.animity.extensions

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Repositories the user added and the extensions installed from them.
 *
 * Repository URLs live in [SharedPreferences]; each installed extension is `extensions/<id>.js`
 * in app storage, listed in `extensions/installed.json`. A script is saved only when its SHA-256
 * matches the one its repository lists.
 */
@Singleton
class ExtensionManager
@Inject
constructor(
    @ApplicationContext context: Context,
    private val preferences: SharedPreferences,
) {
    private val gson = Gson()
    private val dir = File(context.filesDir, "extensions")
    private val installedFile = File(dir, "installed.json")
    private val lock = Mutex()

    private val _state = MutableStateFlow(ExtensionsState(installed = readInstalled()))
    val state: StateFlow<ExtensionsState> = _state.asStateFlow()

    val installed: List<InstalledExtension> get() = _state.value.installed

    fun script(id: String): String? = File(dir, "$id.js").takeIf(File::isFile)?.readText()

    /** Fetches every repository's index again. */
    suspend fun refresh() {
        val urls = repoUrls()
        val repos = coroutineScope { urls.map { url -> async { load(url) } }.awaitAll() }
        _state.update { it.copy(repos = repos) }
    }

    /** Adds a repository after its index loads; returns why it was refused, or null. */
    suspend fun addRepo(input: String): String? {
        val url = ExtensionHttp.parse(input.trim())?.toString() ?: return "Enter an http or https URL"
        val repo = load(url)
        if (repo.error != null) return repo.error
        lock.withLock {
            val urls = repoUrls()
            if (url !in urls) saveRepoUrls(urls + url)
        }
        _state.update { state -> state.copy(repos = state.repos.filter { it.url != url } + repo) }
        return null
    }

    /** Removes the repository; extensions installed from it stay until removed. */
    suspend fun removeRepo(url: String) {
        lock.withLock { saveRepoUrls(repoUrls() - url) }
        _state.update { state -> state.copy(repos = state.repos.filter { it.url != url }) }
    }

    suspend fun install(extension: AvailableExtension) {
        if (!extension.isSupported) throw IOException("${extension.name} needs a newer Animity")
        val bytes = ExtensionHttp.download(extension.fileUrl)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (digest != extension.sha256) throw IOException("${extension.name} does not match its repository's checksum")
        lock.withLock {
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                // Write then rename, so a half written script is never loaded.
                val temp = File(dir, "${extension.id}.js.tmp")
                temp.writeBytes(bytes)
                if (!temp.renameTo(File(dir, "${extension.id}.js"))) throw IOException("Could not save ${extension.name}")
                val entry = InstalledExtension(extension.id, extension.name, extension.version, extension.lang, extension.repoUrl)
                writeInstalled(installed.filter { it.id != extension.id } + entry)
            }
        }
    }

    suspend fun uninstall(id: String) {
        lock.withLock {
            withContext(Dispatchers.IO) {
                File(dir, "$id.js").delete()
                writeInstalled(installed.filter { it.id != id })
            }
        }
    }

    private suspend fun load(url: String): RepoState =
        try {
            val index = gson.fromJson(ExtensionHttp.download(url).decodeToString(), RepoIndex::class.java)
                ?: throw JsonParseException("Empty index")
            val base = ExtensionHttp.parse(url)
            val extensions = index.extensions.orEmpty().mapNotNull { item ->
                item.validated(url) { file -> base?.resolve(file)?.toString() }
            }.distinctBy { it.id }
            RepoState(url, index.name?.trim()?.take(60), extensions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: JsonParseException) {
            RepoState(url, null, emptyList(), "This URL is not an Animity repository")
        } catch (e: Exception) {
            RepoState(url, null, emptyList(), e.message ?: "Could not load the repository")
        }

    private fun repoUrls(): List<String> =
        preferences.getString(KEY_REPOS, null)?.let { json ->
            runCatching { gson.fromJson<List<String>>(json, stringList) }.getOrNull()
        }.orEmpty()

    private fun saveRepoUrls(urls: List<String>) {
        preferences.edit { putString(KEY_REPOS, gson.toJson(urls)) }
    }

    private fun readInstalled(): List<InstalledExtension> =
        runCatching {
            gson.fromJson<List<InstalledExtension>>(installedFile.readText(), installedList)
        }.getOrNull().orEmpty().filter { File(dir, "${it.id}.js").isFile }

    private fun writeInstalled(list: List<InstalledExtension>) {
        installedFile.writeText(gson.toJson(list))
        _state.update { it.copy(installed = list) }
    }

    private companion object {
        const val KEY_REPOS = "extensionRepos"
        val stringList = object : TypeToken<List<String>>() {}.type
        val installedList = object : TypeToken<List<InstalledExtension>>() {}.type
    }
}
