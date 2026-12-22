package com.gotify.widget

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class GotifyNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == OFFICIAL_GOTIFY_PACKAGE) {
            GotifySyncWorker.enqueueImmediate(applicationContext)
        }
    }

    companion object {
        const val OFFICIAL_GOTIFY_PACKAGE = "com.github.gotify"
    }
}
