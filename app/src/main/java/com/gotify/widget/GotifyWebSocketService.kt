package com.gotify.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

class GotifyWebSocketService : Service() {

    private val client = OkHttpClient.Builder()
        .pingInterval(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private val reconnectHandler = Handler(Looper.getMainLooper())
    private var isStopping = false

    private val reconnectRunnable = Runnable {
        if (!isStopping) connectWebSocket()
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Connecting to Gotify..."))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !GotifyPrefs.isConfigured(this)) {
            isStopping = true
            stopSelf()
            return START_NOT_STICKY
        }
        isStopping = false
        connectWebSocket()
        return START_STICKY
    }

    private fun connectWebSocket() {
        reconnectHandler.removeCallbacks(reconnectRunnable)
        webSocket?.close(1000, "Reconnecting")

        val serverUrl = GotifyPrefs.getServerUrl(this)
        val token = GotifyPrefs.getClientToken(this)
        if (serverUrl.isBlank() || token.isBlank()) return

        val wsUrl = when {
            serverUrl.startsWith("https://") -> "wss://" + serverUrl.removePrefix("https://")
            serverUrl.startsWith("http://") -> "ws://" + serverUrl.removePrefix("http://")
            else -> "wss://$serverUrl"
        }.trimEnd('/') + "/stream?token=$token"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                updateNotification("Connected • Real-time sync active")
                GotifySyncWorker.enqueueImmediate(applicationContext)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                // Any incoming JSON frame from /stream triggers an immediate sync
                GotifySyncWorker.enqueueImmediate(applicationContext)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                updateNotification("Disconnected • Retrying...")
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!isStopping) {
                    updateNotification("Connection closed • Retrying...")
                    scheduleReconnect()
                }
            }
        })
    }

    private fun scheduleReconnect() {
        reconnectHandler.removeCallbacks(reconnectRunnable)
        reconnectHandler.postDelayed(reconnectRunnable, 10_000L)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Gotify Real-Time Stream",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the Gotify widget updated in real time"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_refresh)
            .setContentTitle("Gotify Widget")
            .setContentText(statusText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun updateNotification(statusText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    override fun onDestroy() {
        isStopping = true
        reconnectHandler.removeCallbacks(reconnectRunnable)
        webSocket?.close(1000, "Service destroyed")
        client.dispatcher.executorService.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "gotify_ws_channel"
        private const val NOTIFICATION_ID = 5001
        const val ACTION_START = "com.gotify.widget.ACTION_START_WS"
        const val ACTION_STOP = "com.gotify.widget.ACTION_STOP_WS"

        fun start(context: Context) {
            if (!GotifyPrefs.isConfigured(context)) return
            val intent = Intent(context, GotifyWebSocketService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GotifyWebSocketService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
