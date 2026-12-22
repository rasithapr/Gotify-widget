package com.gotify.widget

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GotifyApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun fetchMessages(serverUrl: String, clientToken: String, limit: Int): FetchResult {
        val baseUrl = serverUrl.trim().trimEnd('/')
        if (baseUrl.isEmpty() || clientToken.isBlank()) {
            return FetchResult.Error("Server URL or client token is missing.")
        }

        val appNames = fetchApplicationsMap(baseUrl, clientToken)

        val url = "$baseUrl/message?limit=${limit.coerceIn(1, 100)}&since=0"
        val request = Request.Builder()
            .url(url)
            .header("X-Gotify-Key", clientToken.trim())
            .get()
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return FetchResult.Error("HTTP ${response.code}: ${response.message.ifBlank { "Request failed" }}")
                }

                val root = JSONObject(body)
                val arr = root.optJSONArray("messages") ?: JSONArray()
                val messages = buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val appId = obj.optLong("appid", 0L)
                        add(
                            GotifyMessage(
                                id = obj.optLong("id", 0L),
                                appId = appId,
                                appName = appNames[appId] ?: "App #$appId",
                                title = obj.optString("title", "Gotify"),
                                message = obj.optString("message", ""),
                                priority = obj.optInt("priority", 0),
                                date = obj.optString("date", "")
                            )
                        )
                    }
                }
                FetchResult.Success(messages)
            }
        } catch (e: Exception) {
            FetchResult.Error(e.localizedMessage ?: "Network error while contacting Gotify.")
        }
    }

    private fun fetchApplicationsMap(baseUrl: String, clientToken: String): Map<Long, String> {
        val request = Request.Builder()
            .url("$baseUrl/application")
            .header("X-Gotify-Key", clientToken.trim())
            .get()
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyMap()
                val body = response.body?.string().orEmpty()
                val arr = JSONArray(body)
                buildMap(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        put(obj.optLong("id"), obj.optString("name", "Gotify"))
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}
