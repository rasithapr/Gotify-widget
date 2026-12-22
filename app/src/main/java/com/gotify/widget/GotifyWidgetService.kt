package com.gotify.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class GotifyWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return GotifyRemoteViewsFactory(applicationContext)
    }
}

private class GotifyRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<GotifyMessage> = emptyList()
    private val timeFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault())

    override fun onCreate() {
        items = GotifyPrefs.getCachedMessages(context)
    }

    override fun onDataSetChanged() {
        items = GotifyPrefs.getCachedMessages(context)
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews? {
        if (position !in items.indices) return null
        val item = items[position]

        val views = RemoteViews(context.packageName, R.layout.widget_gotify_item)
        views.setTextViewText(R.id.item_title, item.title.ifBlank { item.appName })
        views.setTextViewText(R.id.item_message, item.message)
        views.setTextViewText(R.id.item_app, item.appName)
        views.setTextViewText(R.id.item_time, formatRelativeTime(item.date))

        val priorityColor = when {
            item.priority >= 8 -> Color.parseColor("#E53935") // High
            item.priority >= 4 -> Color.parseColor("#FB8C00") // Medium
            else -> Color.parseColor("#1E88E5")               // Normal / Low
        }
        views.setInt(R.id.item_priority_bar, "setBackgroundColor", priorityColor)

        val fillInIntent = Intent().apply {
            putExtra("message_id", item.id)
        }
        views.setOnClickFillInIntent(R.id.item_root, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun formatRelativeTime(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return runCatching {
            val instant = OffsetDateTime.parse(isoDate).toInstant()
            val diffMillis = (System.currentTimeMillis() - instant.toEpochMilli()).coerceAtLeast(0L)
            val mins = TimeUnit.MILLISECONDS.toMinutes(diffMillis)
            val hours = TimeUnit.MILLISECONDS.toHours(diffMillis)
            val days = TimeUnit.MILLISECONDS.toDays(diffMillis)
            when {
                mins < 1 -> "now"
                mins < 60 -> "${mins}m ago"
                hours < 24 -> "${hours}h ago"
                days < 7 -> "${days}d ago"
                else -> timeFormatter.format(instant)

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
        }.getOrDefault(isoDate.take(10))
    }
}
