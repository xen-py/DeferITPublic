// ProctorAutoAssignWorker.kt
package com.gforce.deferit

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * A background worker that automatically assigns proctors to unassigned deferral sessions.
 *
 * This worker runs periodically (scheduled by [AutoAssignScheduler]) and performs the following:
 * 1. Fetches all deferral sessions from Firebase.
 * 2. Fetches all proctors and their availability.
 * 3. Identifies unassigned sessions and finds available proctors based on the day of the week.
 * 4. Assigns proctors evenly by tracking their current assignment counts.
 * 5. Updates the session records in Firebase with the assigned proctor's details.
 *
 * @param context The application context.
 * @param params Parameters for the work request.
 */
class ProctorAutoAssignWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    /**
     * Executes the background work.
     * @return The [Result] of the work (Success, Failure, or Retry).
     */
    override suspend fun doWork(): Result {
        return try {
            Log.d("AutoAssign", "Running weekly proctor auto-assignment...")

            val database = Firebase.database.reference

            // Get all sessions
            val sessions = getSessionsFromFirebase(database)
            // Get all proctors
            val proctors = getProctorsFromFirebase(database)

            if (sessions.isEmpty() || proctors.isEmpty()) {
                Log.d("AutoAssign", "No sessions or proctors found, skipping.")
                return Result.success()
            }

            // Auto-assign logic — assign proctors evenly to unassigned sessions
            val proctorCounts = proctors.associate { it["id"] as String to (it["assignedCount"] as? Long ?: 0L).toInt() }.toMutableMap()

            sessions.forEach { session ->
                val assignedProctor = session["assignedProctorId"] as? String
                if (assignedProctor.isNullOrEmpty()) {
                    val sessionDay = session["day"] as? String ?: return@forEach
                    val sessionId = session["id"] as? String ?: return@forEach

                    // Find available proctors for this day, sorted by least assigned
                    val available = proctors.filter { proctor ->
                        val availableDays = proctor["availableDays"] as? List<*> ?: emptyList<String>()
                        availableDays.contains(sessionDay)
                    }.sortedBy { proctor ->
                        proctorCounts[proctor["id"] as String] ?: 0
                    }

                    if (available.isNotEmpty()) {
                        val chosen = available.first()
                        val chosenId = chosen["id"] as String
                        val chosenName = chosen["name"] as? String ?: "Unknown"

                        // Update session in Firebase
                        database.child("sessions").child(sessionId).child("assignedProctorId").setValue(chosenId)
                        database.child("sessions").child(sessionId).child("assignedProctorName").setValue(chosenName)

                        proctorCounts[chosenId] = (proctorCounts[chosenId] ?: 0) + 1

                        Log.d("AutoAssign", "Assigned $chosenName to session $sessionId")
                    }
                }
            }

            Log.d("AutoAssign", "Auto-assignment complete.")
            Result.success()
        } catch (e: Exception) {
            Log.e("AutoAssign", "Auto-assignment failed: ${e.message}")
            Result.retry()
        }
    }

    /**
     * Fetches all session records from the Firebase "sessions" node.
     */
    private suspend fun getSessionsFromFirebase(database: com.google.firebase.database.DatabaseReference): List<Map<String, Any>> {
        return suspendCancellableCoroutine { continuation ->
            database.child("sessions").addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val sessions = mutableListOf<Map<String, Any>>()
                    for (child in snapshot.children) {
                        val map = child.value as? Map<String, Any>
                        if (map != null) {
                            val sessionWithId = map.toMutableMap()
                            sessionWithId["id"] = child.key ?: ""
                            sessions.add(sessionWithId)
                        }
                    }
                    continuation.resume(sessions)
                }

                override fun onCancelled(error: DatabaseError) {
                    continuation.resume(emptyList())
                }
            })
        }
    }

    /**
     * Fetches all proctor records from the Firebase "proctors" node.
     */
    private suspend fun getProctorsFromFirebase(database: com.google.firebase.database.DatabaseReference): List<Map<String, Any>> {
        return suspendCancellableCoroutine { continuation ->
            database.child("proctors").addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val proctors = mutableListOf<Map<String, Any>>()
                    for (child in snapshot.children) {
                        val map = child.value as? Map<String, Any>
                        if (map != null) {
                            val proctorWithId = map.toMutableMap()
                            proctorWithId["id"] = child.key ?: ""
                            proctors.add(proctorWithId)
                        }
                    }
                    continuation.resume(proctors)
                }

                override fun onCancelled(error: DatabaseError) {
                    continuation.resume(emptyList())
                }
            })
        }
    }
}