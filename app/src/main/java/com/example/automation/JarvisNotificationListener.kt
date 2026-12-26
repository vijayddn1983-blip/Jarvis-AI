package com.example.automation

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationSnapshot(
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long
)

/**
 * Reads active non-ongoing notifications ONLY when the user explicitly requests a summary
 * and has granted Notification Access in Android Settings.
 */
class JarvisNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Never secretly log or transmit notifications.
    }

    fun getCurrentSummarySnapshots(limit: Int = 8): List<NotificationSnapshot> {
        val active = runCatching { activeNotifications }.getOrNull() ?: return emptyList()
        return active
            .filter { !it.isOngoing && it.packageName != packageName }
            .sortedByDescending { it.postTime }
            .take(limit)
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                if (title.isBlank() && text.isBlank()) return@mapNotNull null
                val shortApp = sbn.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                NotificationSnapshot(
                    packageName = shortApp,
                    title = title,
                    text = text.take(120),
                    postTime = sbn.postTime
                )
            }
    }

    companion object {
        @Volatile
        var instance: JarvisNotificationListener? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
