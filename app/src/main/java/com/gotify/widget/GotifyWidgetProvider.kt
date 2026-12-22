package com.gotify.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GotifyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
        if (GotifyPrefs.isConfigured(context)) {
            GotifySyncWorker.schedulePeriodic(context, GotifyPrefs.getRefreshMinutes(context))
            GotifySyncWorker.enqueueImmediate(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> {
                GotifySyncWorker.enqueueImmediate(context)
            }
            ACTION_CLEAR -> {
                GotifyPrefs.clearMessages(context)
                refreshAllWidgets(context)
            }
            ACTION_ITEM_CLICK -> {
                val serverUrl = GotifyPrefs.getServerUrl(context)
                val targetIntent = if (serverUrl.isNotBlank()) {
                    Intent(Intent.ACTION_VIEW, Uri.parse(serverUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                runCatching { context.startActivity(targetIntent) }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.gotify.widget.ACTION_REFRESH"
        const val ACTION_CLEAR = "com.gotify.widget.ACTION_CLEAR"
        const val ACTION_ITEM_CLICK = "com.gotify.widget.ACTION_ITEM_CLICK"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_gotify)

            val subtitle = buildSubtitle(context)
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            // RemoteViewsService adapter for scrollable ListView
            val serviceIntent = Intent(context, GotifyWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list_view, serviceIntent)
            views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view)

            val emptyMessage = if (GotifyPrefs.isConfigured(context)) {
                val err = GotifyPrefs.getLastError(context)
                if (err.isNotBlank()) "Sync error: $err" else "No notifications yet. Tap refresh."
            } else {
                "Tap the gear icon to set your Gotify server URL & token."
            }
            views.setTextViewText(R.id.widget_empty_view, emptyMessage)

            // Clear button broadcast
            val clearIntent = Intent(context, GotifyWidgetProvider::class.java).apply {
                action = ACTION_CLEAR
            }
            val clearPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 3000,
                clearIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_clear, clearPending)

            // Refresh button broadcast
            val refreshIntent = Intent(context, GotifyWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_refresh, refreshPending)

            // Settings button opens MainActivity
            val settingsIntent = Intent(context, MainActivity::class.java)
            val settingsPending = PendingIntent.getActivity(
                context,
                appWidgetId + 1000,
                settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_settings, settingsPending)

            // Explicit PendingIntent template for scrollable item clicks (Android 14+ safe)
            val itemClickIntent = Intent(context, GotifyWidgetProvider::class.java).apply {
                action = ACTION_ITEM_CLICK
            }
            val itemClickTemplate = PendingIntent.getBroadcast(
                context,
                appWidgetId + 2000,
                itemClickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_list_view, itemClickTemplate)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, GotifyWidgetProvider::class.java)
            )
            for (id in ids) {
                updateWidget(context, manager, id)
            }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view)
        }

        private fun buildSubtitle(context: Context): String {
            if (!GotifyPrefs.isConfigured(context)) return "Not configured"
            val error = GotifyPrefs.getLastError(context)
            if (error.isNotBlank()) return "Sync error"
            val lastSync = GotifyPrefs.getLastSyncTime(context)
            if (lastSync <= 0L) return "Waiting to sync"
            val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(lastSync))
            return "Updated $timeText"
        }

    }
}
