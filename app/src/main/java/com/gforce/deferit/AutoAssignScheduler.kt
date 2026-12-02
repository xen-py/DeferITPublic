// AutoAssignScheduler.kt
package com.gforce.deferit

import android.content.Context
import android.util.Log
import androidx.work.*
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Singleton object responsible for scheduling the automated proctor assignment background task.
 *
 * This scheduler uses [WorkManager] to run [ProctorAutoAssignWorker] on a weekly basis.
 * The task is designed to run every Sunday at 9:00 PM to prepare assignments for the upcoming week.
 */
object AutoAssignScheduler {

    private const val WORK_NAME = "weekly_proctor_auto_assign"

    /**
     * Schedules a periodic background task to automatically assign proctors to deferral slots.
     *
     * The task is scheduled to run every 7 days, starting from the next Sunday at 9:00 PM.
     * It requires an active internet connection to interact with Firebase.
     *
     * @param context The application context.
     */
    fun scheduleWeeklyAutoAssign(context: Context) {
        // Calculate delay until next Sunday at 9:00 PM
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 21) // 9 PM
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            // If it's already past Sunday 9 PM this week, schedule for next week
            if (before(now)) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }

        val initialDelay = target.timeInMillis - now.timeInMillis

        Log.d("AutoAssign", "Scheduling auto-assign. Next run in ${initialDelay / 3600000} hours (${target.time})")

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED) // Needs internet for Firebase
            .build()

        val workRequest = PeriodicWorkRequestBuilder<ProctorAutoAssignWorker>(
            7, TimeUnit.DAYS // Repeat every 7 days
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .addTag("auto_assign")
            .build()

        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )

        Log.d("AutoAssign", "Weekly auto-assign scheduled successfully.")
    }

    /**
     * Cancels any currently scheduled automated proctor assignment tasks.
     * @param context The application context.
     */
    fun cancelAutoAssign(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        Log.d("AutoAssign", "Auto-assign cancelled.")
    }

    /**
     * Immediately triggers a one-time proctor assignment task.
     * Useful for testing or manual overrides.
     *
     * @param context The application context.
     */
    fun runNow(context: Context) {
        val workRequest = OneTimeWorkRequestBuilder<ProctorAutoAssignWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueue(workRequest)
        Log.d("AutoAssign", "Running auto-assign now.")
    }
}
