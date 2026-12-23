package com.gotify.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object GotifyPrefs {
    private const val PREFS_NAME = "gotify_widget_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_CLIENT_TOKEN = "client_token"
    private const val KEY_MESSAGE_LIMIT = "message_limit"
    private const val KEY_REFRESH_MINUTES = "refresh_minutes"
    private const val KEY_CACHED_MESSAGES = "cached_messages"
    private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    private const val KEY_LAST_ERROR = "last_error"
    private const val KEY_LAST_CLEARED_ID = "last_cleared_id"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveConfig(
        context: Context,
        serverUrl: String,
        clientToken: String,
        messageLimit: Int,
        refreshMinutes: Long
    ) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        prefs(context).edit()
            .putString(KEY_SERVER_URL, cleanUrl)
            .putString(KEY_CLIENT_TOKEN, clientToken.trim())
            .putInt(KEY_MESSAGE_LIMIT, messageLimit.coerceIn(5, 100))
            .putLong(KEY_REFRESH_MINUTES, refreshMinutes.coerceAtLeast(15L))
            .putLong(KEY_LAST_CLEARED_ID, 0L)
            .apply()
    }

    fun getServerUrl(context: Context): String =
        prefs(context).getString(KEY_SERVER_URL, "").orEmpty()

    fun getClientToken(context: Context): String =
        prefs(context).getString(KEY_CLIENT_TOKEN, "").orEmpty()

    fun getMessageLimit(context: Context): Int =
        prefs(context).getInt(KEY_MESSAGE_LIMIT, 25)

    fun getRefreshMinutes(context: Context): Long =
        prefs(context).getLong(KEY_REFRESH_MINUTES, 15L).coerceAtLeast(15L)

    fun isConfigured(context: Context): Boolean =
        getServerUrl(context).isNotBlank() && getClientToken(context).isNotBlank()

    fun saveMessages(context: Context, messages: List<GotifyMessage>) {
        val lastClearedId = prefs(context).getLong(KEY_LAST_CLEARED_ID, 0L)
        val filtered = messages.filter { it.id > lastClearedId }

        val array = JSONArray()
        for (item in filtered) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("appId", item.appId)
                put("appName", item.appName)
                put("title", item.title)
                put("message", item.message)
                put("priority", item.priority)
                put("date", item.date)
            }
            array.put(obj)
        }
        prefs(context).edit()
            .putString(KEY_CACHED_MESSAGES, array.toString())
            .putLong(KEY_LAST_SYNC_TIME, System.currentTimeMillis())
            .putString(KEY_LAST_ERROR, "")
            .apply()
    }

    fun clearMessages(context: Context) {
        val currentMaxId = getCachedMessages(context).maxOfOrNull { it.id } ?: 0L
        val previousMaxId = prefs(context).getLong(KEY_LAST_CLEARED_ID, 0L)
        prefs(context).edit()
            .putString(KEY_CACHED_MESSAGES, "[]")
            .putLong(KEY_LAST_CLEARED_ID, maxOf(currentMaxId, previousMaxId))
            .putString(KEY_LAST_ERROR, "")
            .apply()
    }

    fun getCachedMessages(context: Context): List<GotifyMessage> {
        val raw = prefs(context).getString(KEY_CACHED_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        GotifyMessage(
                            id = obj.optLong("id"),
                            appId = obj.optLong("appId"),
                            appName = obj.optString("appName", "Gotify"),
                            title = obj.optString("title", "Notification"),
                            message = obj.optString("message", ""),
                            priority = obj.optInt("priority", 0),
                            date = obj.optString("date", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getLastSyncTime(context: Context): Long =
        prefs(context).getLong(KEY_LAST_SYNC_TIME, 0L)

    fun saveLastError(context: Context, error: String) {
        prefs(context).edit().putString(KEY_LAST_ERROR, error).apply()
    }

    fun getLastError(context: Context): String =
        prefs(context).getString(KEY_LAST_ERROR, "").orEmpty()
}
