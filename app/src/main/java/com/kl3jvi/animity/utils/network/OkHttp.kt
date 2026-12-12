package com.kl3jvi.animity.utils.network

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

val gson = Gson()

suspend fun OkHttpClient.get(
    url: String,
    headers: Map<String, String>,
): ResponseBody = withContext(Dispatchers.IO) {
    val request =
        Request.Builder()
            .url(url)
            .addHeadersFromMap(headers)
            .header("Referer", url)
            .get()
            .build()

    val response = newCall(request).execute()

    if (!response.isSuccessful) {
        return@withContext ResponseBody.create(null, "")
    }

    response.body
}

private fun Request.Builder.addHeadersFromMap(headers: Map<String, String>) =
    apply {
        headers.forEach { (key, value) ->
            header(key, value)
        }
    }

suspend fun OkHttpClient.get(url: String): ResponseBody =
    withContext(Dispatchers.IO) {
        val request =
            Request.Builder()
                .url(url)
                .get()
                .header("Referer", url)
                .build()
        return@withContext newCall(request).execute().body
    }

suspend fun OkHttpClient.post(
    url: String,
    query: String,
    headers: Map<String, String>,
): ResponseBody =
    withContext(Dispatchers.IO) {
        val json = JSONObject()
        json.put("query", query)
        val requestBody =
            json.toString()
                .toRequestBody("application/json".toMediaTypeOrNull())

        val request =
            Request.Builder()
                .url(url)
                .addHeader("content-type", "application/json")
                .post(requestBody)
                .addHeadersFromMap(headers)
                .header("Referer", url)
                .build()
        return@withContext newCall(request).execute().body
    }

fun Response.document(): Document {
    val body = body
    return Jsoup.parse(body.string())
}

inline fun <reified T> ResponseBody.parsed(): T {
    val body = string()
    return gson.fromJson(body, T::class.java)
}

inline fun <reified T> String.parsed(): T? {
    return gson.fromJson(this, T::class.java)
}

fun String.fetchAndParseArray(): Array<Array<Int>> {
    val type = object : TypeToken<Array<Array<Int>>>() {}.type
    return gson.fromJson(this, type) ?: emptyArray()
}
