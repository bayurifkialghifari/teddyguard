package com.karuhundeveloper.teddyguard.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.karuhundeveloper.teddyguard.R

object Notifications {
    const val CHANNEL_ID = "protection_status"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }
}
