package com.ieum.modualert

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.launch

/**
 * Captures incoming notifications (재난문자/정부문자 등) and, when the content
 * looks like a disaster alert or welfare announcement, runs it through the
 * backend analysis pipeline and re-posts a simplified version.
 *
 * Requires the user to grant "notification access" manually via system
 * settings (Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) -- this cannot
 * be requested through a normal runtime permission dialog.
 */
class AlertListenerService : NotificationListenerService() {
    private val processedKeys = HashSet<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return // ignore our own notifications

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (
            extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(android.app.Notification.EXTRA_TEXT)
            )?.toString().orEmpty()

        val combined = listOf(title, text).filter { it.isNotBlank() }.joinToString("\n")
        if (combined.isBlank() || !AlertProcessor.looksRelevant(combined)) return

        val key = "${sbn.packageName}:${sbn.id}:${combined.hashCode()}"
        if (!processedKeys.add(key)) return // already handled this exact notification

        Log.i(TAG, "관련 알림 감지: ${sbn.packageName}")
        AppScope.launch {
            AlertProcessor.process(applicationContext, combined)
        }
    }

    companion object {
        private const val TAG = "AlertListenerService"
    }
}
