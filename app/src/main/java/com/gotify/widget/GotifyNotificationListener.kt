package com.gotify.widget

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class GotifyNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn?.packageName == "com.github.gotify") {
            GotifySyncWorker.enqueueImmediate(applicationContext)
        }
    }
}
