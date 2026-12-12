package com.kl3jvi.animity.extensions

import android.util.Log
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.define
import com.google.gson.Gson
import com.kl3jvi.animity.utils.JsUnpacker
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.Jsoup

/**
 * Runs one function of an installed extension in a fresh QuickJS instance.
 *
 * The script sees only the `animity` object from [PRELUDE]: fetch through [ExtensionHttp], HTML
 * selection with jsoup, URL resolution, the JS unpacker and a log. It has no file, app data or
 * Android access. Values cross the boundary as JSON strings, checked by the caller. Each call is
 * capped in memory, stack, time and number of requests.
 */
@Singleton
class ExtensionRuntime
@Inject
constructor(
    private val manager: ExtensionManager,
) {
    private val gson = Gson()

    /** Calls `function(input)` in the extension and returns its result as JSON. */
    suspend fun call(id: String, function: String, input: Any?): String {
        val script = manager.script(id) ?: throw IOException("Extension $id is not installed")
        return withContext(Dispatchers.Default) {
            withTimeout(CALL_TIMEOUT_MS) {
                val js = QuickJs.create(Dispatchers.Default)
                try {
                    js.memoryLimit = MEMORY_LIMIT_BYTES
                    js.maxStackSize = STACK_LIMIT_BYTES
                    Host(id).install(js)
                    js.evaluate<Any?>(PRELUDE, "prelude.js")
                    js.evaluate<Any?>(script, "$id.js")
                    js.evaluate<String>(
                        "JSON.stringify((await $function(${gson.toJson(input)})) ?? null)",
                        "call.js",
                    ).also { Log.d("Extension:$id", "$function -> ${it.length} chars") }
                } finally {
                    js.close()
                }
            }
        }
    }

    private inner class Host(private val id: String) {
        private val requests = AtomicInteger()

        fun install(js: QuickJs) {
            js.define("__host") {
                asyncFunction("fetch") { args -> fetch(args.getOrNull(0) as? String) }
                function("select") { args ->
                    select(args.getOrNull(0) as? String, args.getOrNull(1) as? String, args.getOrNull(2) as? String)
                }
                function("resolve") { args ->
                    val base = ExtensionHttp.parse(args.getOrNull(0) as? String ?: "")
                    base?.resolve(args.getOrNull(1) as? String ?: "")?.toString()
                }
                function("unpack") { args ->
                    val packed = args.getOrNull(0) as? String
                    JsUnpacker(packed).takeIf { it.detect() }?.unpack()
                }
                function("log") { args -> Log.d("Extension:$id", (args.getOrNull(0) as? String).orEmpty().take(2000)) }
            }
        }

        private suspend fun fetch(json: String?): String {
            if (requests.incrementAndGet() > MAX_REQUESTS) throw IOException("More than $MAX_REQUESTS requests in one call")
            val spec = gson.fromJson(json, FetchSpec::class.java) ?: throw IOException("fetch needs a URL")
            val url = ExtensionHttp.parse(spec.url.orEmpty()) ?: throw IOException("Not an http(s) URL: ${spec.url}")
            val method = spec.method?.uppercase() ?: "GET"
            if (method !in allowedMethods) throw IOException("Method $method is not allowed")
            val body = spec.body?.toRequestBody()
            val request = Request.Builder()
                .url(url)
                .headers(spec.headers.orEmpty().toHeaders())
                .method(method, if (method == "POST") body ?: ByteArray(0).toRequestBody() else null)
                .build()
            return ExtensionHttp.execute(request) { response ->
                gson.toJson(
                    mapOf(
                        "status" to response.code,
                        "url" to response.request.url.toString(),
                        "headers" to response.headers.toMap(),
                        "setCookie" to response.headers("Set-Cookie"),
                        "body" to response.peekBody(ExtensionHttp.MAX_BODY_BYTES).string(),
                    ),
                )
            }
        }

        private fun select(html: String?, css: String?, base: String?): String {
            val elements = Jsoup.parse(html.orEmpty(), base.orEmpty()).select(css.orEmpty()).take(MAX_ELEMENTS)
            return gson.toJson(
                elements.map { element ->
                    mapOf(
                        "text" to element.text(),
                        "html" to element.html(),
                        "outerHtml" to element.outerHtml(),
                        "data" to element.data(),
                        "attrs" to element.attributes().associate { it.key to it.value },
                    )
                },
            )
        }
    }

    private data class FetchSpec(
        val url: String? = null,
        val method: String? = null,
        val headers: Map<String, String>? = null,
        val body: String? = null,
    )

    private companion object {
        const val CALL_TIMEOUT_MS = 60_000L
        const val MEMORY_LIMIT_BYTES = 64L * 1024 * 1024
        const val STACK_LIMIT_BYTES = 1L * 1024 * 1024
        const val MAX_REQUESTS = 60
        const val MAX_ELEMENTS = 2_000
        val allowedMethods = setOf("GET", "POST", "HEAD")

        /** The API extensions write against: `animity.fetch`, `animity.select`, ... */
        val PRELUDE =
            """
            const animity = Object.freeze({
              async fetch(url, options = {}) {
                return JSON.parse(await __host.fetch(JSON.stringify({ url, ...options })));
              },
              select(html, css, baseUrl = "") {
                return JSON.parse(__host.select(String(html ?? ""), String(css), String(baseUrl)));
              },
              resolve(baseUrl, url) { return __host.resolve(String(baseUrl), String(url)); },
              unpack(code) { return __host.unpack(String(code ?? "")); },
              log(...values) { __host.log(values.map(String).join(" ")); },
            });
            """.trimIndent()
    }
}
