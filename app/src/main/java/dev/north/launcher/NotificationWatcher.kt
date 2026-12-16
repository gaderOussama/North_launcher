package dev.north.launcher

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Latest notification line per package. Memory only: never saved or sent anywhere. */
object NotifStore {
    private val _latest = MutableStateFlow<Map<String, String>>(emptyMap())
    val latest: StateFlow<Map<String, String>> = _latest
    internal fun set(map: Map<String, String>) { _latest.value = map }

    fun hasAccess(ctx: Context): Boolean {
        val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(ctx, NotificationWatcher::class.java)
        return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}

class NotificationWatcher : NotificationListenerService() {
    override fun onListenerConnected() = rebuild()
    override fun onListenerDisconnected() = NotifStore.set(emptyMap())
    override fun onNotificationPosted(sbn: StatusBarNotification) = rebuild()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = rebuild()

    private fun rebuild() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        NotifStore.set(
            active.asSequence()
                .filter { it.isClearable && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
                .sortedBy { it.postTime }
                .mapNotNull { sbn -> line(sbn)?.let { sbn.packageName to it } }
                .toMap() // later (newer) entries win
        )
    }

    private fun line(sbn: StatusBarNotification): String? {
        val e = sbn.notification.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        return when {
            title.isNotEmpty() && text.isNotEmpty() -> "$title · $text"
            else -> (title + text).ifEmpty { null }
        }
    }
}
