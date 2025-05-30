package com.example.transittracker.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.transittracker.R

object NotificationUtils {

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_name)
            val descriptionText = context.getString(R.string.notification_channel_description)
            val importance = NotificationManager.IMPORTANCE_LOW // Low importance for less intrusive foreground notification
            val channel = NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID, name, importance).apply {
                description = descriptionText
                // Configure other channel properties if needed (e.g., lights, vibration - though usually not for low importance)
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun buildForegroundNotification(context: Context, contentText: String? = null): Notification {
        return NotificationCompat.Builder(context, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(context.getString(R.string.tracking_notification_title))
            .setContentText(contentText ?: context.getString(R.string.tracking_notification_text))
            .setSmallIcon(R.drawable.ic_stat_directions_bus) // Replace with your actual icon
            .setOngoing(true) // Makes the notification persistent
            .setSilent(true) // To avoid sound on each update if content changes
            .setPriority(NotificationCompat.PRIORITY_LOW) // Matches channel importance
            .build()
    }

    fun updateNotification(context: Context, notificationId: Int, newText: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = buildForegroundNotification(context, newText)
        notificationManager.notify(notificationId, notification)
    }
} 