package com.gforce.deferit.objects

import com.google.firebase.database.IgnoreExtraProperties

/**
 * Represents a specific physical deferral session overseen by a proctor.
 *
 * A [DeferralSlot] is a scheduled window of time where students with approved deferrals
 * can take their rescheduled exams. It manages capacity, scheduling, and resources (like exams to print).
 *
 * @property id The unique identifier for the deferral slot.
 * @property universityId The identifier of the university managing this slot. Defaults to "Grant MacEwan University".
 * @property date The date of the deferral session (Format: "MM/dd/yyyy").
 * @property slotType The integer code for the time of day (1: Morning 9-12pm, 2: Afternoon 1-4pm, 3: Evening 5-8pm).
 * @property startTime The specific start time of the session (e.g., "09:00").
 * @property endTime The specific end time of the session (e.g., "12:00").
 * @property roomID The physical room assigned for this session.
 * @property capacity The maximum number of students allowed in the session.
 * @property proctorId The unique ID of the proctor assigned to oversee this specific session.
 * @property approvedRequestIds List of [DeferralRequest] IDs that have been assigned to this slot.
 * @property examsToPrint List of [Exam] IDs that the proctor needs to prepare/print for this session.
 * @property instructorContactIds List of IDs for instructors associated with the exams in this session.
 */
@IgnoreExtraProperties
data class DeferralSlot(
    val id: String = "",
    val universityId: String = "Grant MacEwan University",
    val date: String = "",        // MM/DD/YYYY
    val slotType: Int = 1,        // 1=9-12pm, 2=1-4pm, 3=5-8pm
    val startTime: String = "",
    val endTime: String = "",
    val roomID: String = "",
    val capacity: Int = 40,
    val proctorId: String = "",   // The proctor assigned to oversee this specific session
    
    // The Session Roster
    val approvedRequestIds: List<String> = emptyList(),
    
    // Proctor Coordination Info
    val examsToPrint: List<String> = emptyList(),      // Distinct list of Exam IDs needed
    val instructorContactIds: List<String> = emptyList() // Original instructors for these exams
) {
    /**
     * Checks if the slot has reached its maximum student capacity.
     * @return `true` if full, `false` otherwise.
     */
    fun isFull(): Boolean = approvedRequestIds.size >= capacity

    /**
     * @return The number of students currently enrolled in this deferral session.
     */
    fun currentEnrolled(): Int = approvedRequestIds.size
}
