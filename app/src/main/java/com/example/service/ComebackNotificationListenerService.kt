package com.example.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.ComebackApp

class ComebackNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            (applicationContext as? ComebackApp)?.logger?.log("NotifListener", "Connected")
        } catch (_: Throwable) {
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            (applicationContext as? ComebackApp)?.logger?.log("NotifListener", "Disconnected")
        } catch (_: Throwable) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Only bound for MediaSessionManager.getActiveSessions access
    }
}
