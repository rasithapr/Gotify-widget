package com.gotify.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class GotifySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val serverUrl = GotifyPrefs.getServerUrl(applicationContext)
        val token = GotifyPrefs.getClientToken(applicationContext)
        val limit = GotifyPrefs.getMessageLimit(applicationContext)

        if (serverUrl.isBlank() || token.isBlank()) {
            GotifyWidgetProvider.refreshAllWidgets(applicationContext)
            return@withContext Result.success()
        }

        when (val result = GotifyApiClient.fetchMessages(serverUrl, token, limit)) {
            is FetchResult.Success -> {
                GotifyPrefs.saveMessages(applicationContext, result.messages)
                GotifyWidgetProvider.refreshAllWidgets(applicationContext)
                Result.success()
            }
            is FetchResult.Error -> {
                GotifyPrefs.saveLastError(applicationContext, result.reason)
                GotifyWidgetProvider.refreshAllWidgets(applicationContext)
                Result.retry()
            }
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "gotify_periodic_sync"
        private const val ONE_TIME_WORK_NAME = "gotify_immediate_sync"
        private const val ALARM_REQUEST_CODE = 4001

        fun enqueueImmediate(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<GotifySyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun schedulePeriodic(context: Context, intervalMinutes: Long) {
            cancelLegacyAlarm(context)
            val safeMinutes = intervalMinutes.coerceAtLeast(15L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<GotifySyncWorker>(
                safeMinutes, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancelLegacyAlarm(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, GotifyWidgetProvider::class.java).apply {
                action = GotifyWidgetProvider.ACTION_REFRESH
            }
            val pending = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pending)
        }
    }
}
