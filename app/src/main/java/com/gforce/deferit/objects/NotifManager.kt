package com.gforce.deferit.objects

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gforce.deferit.AlarmReceiver
import com.gforce.deferit.MainActivity
import com.gforce.deferit.R
import com.gforce.deferit.database.Database

/**
 * Singleton utility for managing all types of user notifications.
 *
 * This object handles:
 * 1. **System Notifications**: Creating channels and posting immediate alerts.
 * 2. **Database Notifications**: Syncing in-app notification records with Firebase.
 * 3. **Scheduled Alarms**: Setting precision timers for future exam alerts via [AlarmManager].
 */
object NotifManager {
    private const val CHANNEL_ID = "deferit_notifications"
    private const val CHANNEL_NAME = "General Notifications"
    private const val CHANNEL_DESC = "Notifications for exam updates and availability"

    /**
     * Initializes the notification channel required for Android O and above.
     * @param context The application context.
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Posts an immediate system notification based on a [Notification] object.
     * @param context The application context.
     * @param notif The notification data.
     * @param notificationId Unique ID for this notification instance.
     */
    fun showNotification(
        context: Context,
        notif: Notification,
        notificationId: Int = System.currentTimeMillis().toInt()
    ) {
        // Check for POST_NOTIFICATIONS permission (Required for Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        // Intent to open the app when notification is clicked
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notif.title)
            .setContentText(notif.body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            notify(notificationId, builder.build())
        }
    }

    /** Overloaded method to post a system notification using raw strings. */
    fun showNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int = System.currentTimeMillis().toInt()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            notify(notificationId, builder.build())
        }
    }

    /** Fetches and displays all notifications stored in the database for a user. */
    suspend fun displayNotificationsFromDatabase(
        userId: String,
        showNotification: (String, String) -> Unit
    ) {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        for (notif in notifs) {
            showNotification(notif.title ?: "", notif.body ?: "")
        }

    }

    /** Triggers a custom notification display via a callback. */
    fun displayCustomNotification(notif: Notification, showNotification: (String, String) -> Unit) {
        showNotification(notif.title ?: "", notif.body ?: "")
    }

    /** Triggers multiple custom notification displays via a callback. */
    fun displayCustomNotificationList(
        array: ArrayList<Notification>,
        showNotification: (String, String) -> Unit
    ) {
        for (notif in array) {
            showNotification(notif.title ?: "", notif.body ?: "")
        }
    }

    /**
     * Filters and displays database notifications based on their status.
     * @param type 0: New, 1: Read, 2: Deleted, 3: Pending
     */
    suspend fun displayNotificationsOfTypeFromDatabase(
        userId: String,
        type: Int,
        showNotification: (String, String) -> Unit
    ) {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        val typeList = arrayOf("New", "Read", "Deleted", "Pending")
        for (notif in notifs) {
            if (notif.status?.equals(typeList[type], true) == true){
                showNotification(notif.title ?: "", notif.body ?: "")
            }
        }
    }


    /** Retrieves a list of notifications matching a specific status index. */
    suspend fun getNotificationsOfTypeFromDatabase(
        userId: String,
        type: Int
    ): ArrayList<Notification>? {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        val typeList = arrayOf("New", "Read", "Deleted", "Pending")
        val list = ArrayList<Notification>()
        for (notif in notifs) {
            if (notif.status?.equals(typeList[type], true) == true) {
                list.add(notif)
            }

        }
        return list
    }

    /** Persists a new notification to the database for a specific user. */
    suspend fun addNotificationToDatabase(userId: String, notif: Notification): Boolean {
        return Database.addNotificationToDatabase(userId, notif)
    }

    /** Updates the status string of an existing notification record. */
    suspend fun changeNotificationStatus(
        userId: String,
        notif: Notification,
        status: String
    ): Boolean {
        val newNotif = notif.copy(status = status)
        return Database.replaceNotification(userId, notif, newNotif)
    }

    /** Removes a specific notification record from the user's database node. */
    suspend fun removeNotificationFromDatabase(userId: String, notif: Notification): Boolean {
        return Database.removeNotificationFromDatabase(userId, notif)
    }

    /** Overwrites an old notification record with a new one. */
    suspend fun replaceNotification(userId: String, old: Notification, new: Notification): Boolean {
        return Database.replaceNotification(userId, old, new)
    }

    /** Wipes all notification records for a user. */
    suspend fun clearNotifications(userId: String): Boolean {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        for (notif in notifs) {
            Database.removeNotificationFromDatabase(userId, notif)
        }
        return true
    }

    /** Wipes all notifications of a specific status for a user. */
    suspend fun clearNotificationOfType(userId: String, type: Int): Boolean {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        val typeList = arrayOf("New", "Read", "Deleted", "Pending")
        for (notif in notifs) {
            if (notif.status == typeList[type]) {
                Database.removeNotificationFromDatabase(userId, notif)
            }
        }
        return true
    }

    /** @return The total number of notifications for a user. */
    suspend fun getNotificationCount(userId: String): Int {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        return notifs.size
    }

    /** @return The count of notifications matching a specific status index. */
    suspend fun getNotificationCountOfType(userId: String, type: Int): Int {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        val typeList = arrayOf("New", "Read", "Deleted", "Pending")

        var count = 0
        for (notif in notifs) {
            if (notif.status?.equals(typeList[type], true) == true) {
                count++
            }
        }
        return count
    }

    /** @return The full list of [Notification] objects for a user. */
    suspend fun getNotificationList(userId: String): ArrayList<Notification> {
        return Database.getNotificationsFromDatabaseSimple(userId)
    }

    /** Sets the status of all notifications for a user to "Read". */
    suspend fun markAllNotificationsAsRead(userId: String): Boolean {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        for (notif in notifs) {
            changeNotificationStatus(userId, notif, "Read")
        }
        return true
    }

    /** Creates and saves a notification about a newly scheduled exam. */
    suspend fun addExamNotification(userId: String, exam: Exam): Boolean {
        val notif = Notification("New Exam",
            "You have a new exam: ${exam.getName()} on ${exam.getDate()}",
            "New",
            exam)
        return addNotificationToDatabase(userId, notif)
    }

    /** Displays all "New Exam" notifications via a callback. */
    suspend fun showExamNotifications(userId: String, showNotification: (String, String) -> Unit) {
        val notifs = Database.getNotificationsFromDatabaseSimple(userId)
        for (notif in notifs) {
            if (notif.title == "New Exam") {
                showNotification(notif.title ?: "", notif.body ?: "")
            }
        }
    }

    /**
     * Schedules a precise system alarm for a future point in time.
     *
     * This method handles API version differences (Android M+ Doze mode) and
     * permission checks for exact alarms on Android 12+.
     *
     * @param context Application context.
     * @param timeInMillis Trigger time in UTC milliseconds.
     * @param title Title for the triggered notification.
     * @param body Body text for the triggered notification.
     */
    fun setAlarm(context: Context, timeInMillis: Long, title: String, body: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver()::class.java)

        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        intent.putExtra("title", title)
        intent.putExtra("body", body)




        // Android 12+ (API 31+) requires special permission for exact alarms
        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canScheduleExact) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    // Allows firing even in "Doze Mode" (battery saving)
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
                }
            } catch (e: SecurityException) {
                // Fallback to inexact alarm if security exception occurs
                scheduleInexactAlarm(alarmManager, timeInMillis, pendingIntent)
            }
        } else {
            // Fallback to inexact alarm if exact is not allowed
            scheduleInexactAlarm(alarmManager, timeInMillis, pendingIntent)
        }
    }

    /** Schedules a non-exact alarm that respects system battery saving policies. */
    private fun scheduleInexactAlarm(alarmManager: AlarmManager, timeInMillis: Long, pendingIntent: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        }
    }
}

/**
 * Data class representing an in-app or system notification.
 *
 * @property title The headline of the notification.
 * @property body The main content text.
 * @property status The current state (e.g., "NEW", "READ").
 * @property data Optional generic data payload associated with the notification.
 */
data class Notification(
    var title: String? = "",
    var body: String? = "",
    var status: String? = "NEW",
    var data: Any? = null
)
