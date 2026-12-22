package com.gotify.widget

data class GotifyMessage(
    val id: Long,
    val appId: Long,
    val appName: String,
    val title: String,
    val message: String,
    val priority: Int,
    val date: String
)

sealed class FetchResult {
    data class Success(val messages: List<GotifyMessage>) : FetchResult()
    data class Error(val reason: String) : FetchResult()
}
