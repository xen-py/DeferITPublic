package com.gforce.deferit

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gforce.deferit.objects.NotifManager
import com.gforce.deferit.ui.theme.GForceDeferITTheme

/**
 * The main entry point of the DeferIT application.
 *
 * This Activity is responsible for:
 * - Initializing the Compose UI environment.
 * - Setting up system-level notification channels.
 * - Requesting necessary runtime permissions (specifically for notifications on Android 13+).
 * - Scheduling recurring background tasks via [AutoAssignScheduler].
 * - Hosting the central navigation hub [AppNavigation].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createNotificationChannel()
        requestNotificationPermission() // Call this to request permission
        //NotifManager.createNotificationChannel(this)
        // If targeting Android 13+, request permission at runtime
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        
        // Start the weekly automated proctor assignment scheduler
        AutoAssignScheduler.scheduleWeeklyAutoAssign(context = this)
        
        setContent {
            // NotifManager.showNotification(this, "IF you can see this", "Notification Manager works"
            /**
            var word by remember { mutableStateOf("") }
            val db = remember { Database() }
            var userReturned by remember { mutableStateOf<User?>(null) }
             */
            /**
            LaunchedEffect(key1 = true) {
            val testId = UserID.getUserId("Austin")
            word = db.updateUserSimple(testId, 3, "testEmail6").toString()
            }
             */

            GForceDeferITTheme {
                // Initialize the main navigation graph
                AppNavigation(application, ::showBasicNotification)
            }
        }
    }



    /** Requests notification permissions for devices running Android 13 (Tiramisu) or higher. */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                // Permission granted - notifications enabled
            } else {
                // Permission denied - notifications disabled
            }
        }
    private val CHANNEL_ID = "my_channel_id"
    private val CHANNEL_NAME = "My Channel"

    /**
     * Initializes the default notification channel required for Android O and above.
     */
    private fun createNotificationChannel() {
        // Create the NotificationChannel, but only on API 26+ because
        // the NotificationChannel class is new and not in the support library
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_DEFAULT // or HIGH for more intrusive
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "Description of my channel"
            }
            // Register the channel with the system
            val notificationManager: NotificationManager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Triggers a simple system notification.
     *
     * @param title The headline text of the notification.
     * @param body The descriptive content text of the notification.
     */
    fun showBasicNotification(title:String, body:String) {
        val notificationId = 1

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification) // Required small icon
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT) // for Android 7.1 and lower
            // Optional: set a tap action
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true) // Dismisses the notification when tapped

        // Show the notification
        with(NotificationManagerCompat.from(this)) {
            // notificationId is a unique int for each notification that you must define
            if (ActivityCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                // This check is necessary, even if we request permission before calling.
                // The user could have revoked the permission in the meantime.
                return
            }
            notify(notificationId, builder.build())
        }
    }

    /**
     * Creates an intent that re-opens the [MainActivity] when a notification is tapped.
     */
    private fun createPendingIntent(): PendingIntent {
        val intent = Intent(this, this::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

}