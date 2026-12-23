package dev.graphite.launcher

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow

/** Packages that currently have a dismissible notification; drives the dots on icons. */
object Badges {
    val packages = MutableStateFlow<Set<String>>(emptySet())

    fun isEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        val me = ComponentName(context, NotifService::class.java)
        return flat.orEmpty().split(":").any { ComponentName.unflattenFromString(it) == me }
    }
}

/** Only reads which packages have notifications. No notification content is read or stored. */
class NotifService : NotificationListenerService() {
    override fun onListenerConnected() = refresh()

    override fun onListenerDisconnected() {
        Badges.packages.value = emptySet()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val active = try {
            activeNotifications
        } catch (e: SecurityException) {
            // The listener can be unbound between the callback and this call.
            null
        }
        Badges.packages.value = active.orEmpty().filter { it.isClearable }.map { it.packageName }.toSet()
    }
}
