package com.gforce.deferit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gforce.deferit.objects.NotifManager

/**
 * BroadcastReceiver responsible for re-scheduling exam alarms after a device reboot.
 *
 * This receiver listens for the [Intent.ACTION_BOOT_COMPLETED] broadcast. Upon receiving it,
 * it retrieves all saved exam alarm times from "ExamPrefs" and re-registers them with the
 * [NotifManager] if they are still in the future.
 */
class BootReceiver : BroadcastReceiver() {
    /**
     * Called when the system broadcast is received.
     *
     * @param context The Context in which the receiver is running.
     * @param intent The Intent being received.
     */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val sharedPrefs = context.getSharedPreferences("ExamPrefs", Context.MODE_PRIVATE)
            for (exam in sharedPrefs.all) {
                val savedTime = exam.value as Long
                val date = java.util.Date(savedTime)
                if (savedTime > System.currentTimeMillis()) {
                    // Re-set the alarm using the shared notification manager utility
                    NotifManager.setAlarm(context,
                        savedTime, "Upcoming Exam!: ${exam.key.filter { it.isLetter() }}",
                        "You have an upcoming exam on ${date.toString()}")
                }
            }

        }
    }
}
