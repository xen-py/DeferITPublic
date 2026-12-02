package com.gforce.deferit

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * BroadcastReceiver responsible for handling scheduled exam alarms.
 *
 * When an alarm is triggered, this receiver creates a notification channel (if needed)
 * and displays a high-priority notification to the user about their upcoming exam.
 */
class AlarmReceiver() : BroadcastReceiver() {
    /**
     * Called when the alarm intent is received.
     *
     * @param context The Context in which the receiver is running.
     * @param intent The Intent being received, containing "title" and "body" extras for the notification.
     */
    override fun onReceive(context: Context, intent: Intent) {
        val channelId = "ALARM_CHANNEL_ID"

        // 1. Create the Notification Channel (Required for API 26+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Alarm Notifications", NotificationManager.IMPORTANCE_HIGH)
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
        val title = intent.getStringExtra("title") ?: "Upcoming Exam!"
        val body = intent.getStringExtra("body") ?: "You have an upcoming exam!"
        // 2. Build the Notification
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        // 3. Show it
        with(NotificationManagerCompat.from(context)) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                // This check is necessary, even if we request permission before calling.
                // The user could have revoked the permission in the meantime.
                return
            }
            notify(1, builder.build())

        }
    }
}
