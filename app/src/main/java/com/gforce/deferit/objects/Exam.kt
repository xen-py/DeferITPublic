@file:Suppress("LiftReturnOrAssignment")

package com.gforce.deferit.objects

import com.gforce.deferit.screens.TimeSlot

/**
 * Represents an academic examination within the university system.
 *
 * This data class stores all relevant details about an exam, including its scheduling,
 * location, and assigned personnel (proctors and instructor).
 *
 * @property examID The unique identifier for the exam.
 * @property name The display name or course code of the exam (e.g., "CMPT 395 - Final").
 * @property date The date the exam is scheduled for, typically in "MM/dd/yyyy" format.
 * @property slot The integer representation of the time slot (1: Morning, 2: Afternoon, 3: Evening).
 * @property proctorIDList A list of unique identifiers for proctors assigned to this exam.
 * @property roomID The identifier for the physical or virtual room where the exam takes place.
 * @property durationMinutes The length of the exam in minutes. Defaults to 180.
 * @property instructorId The unique identifier of the instructor responsible for the course.
 */
data class Exam (
    @get:JvmName("getExamID_prop")
    @set:JvmName("setExamID_prop")
    var examID: String? = null,
    @get:JvmName("getName_prop")
    @set:JvmName("setName_prop")
    var name: String? = null,
    @get:JvmName("getDate_prop")
    @set:JvmName("setDate_prop")
    var date: String? = null,
    @get:JvmName("getSlot_prop")
    @set:JvmName("setSlot_prop")
    var slot: Int? = null,
    @get:JvmName("getProctors_prop")
    var proctorIDList: ArrayList<String>? = null,
    @get:JvmName("getRoomID_prop")
    @set:JvmName("setRoomID_prop")
    var roomID: String? = null,
    @get:JvmName("getDurationMinutes_prop")
    @set:JvmName("setDurationMinutes_prop")
    var durationMinutes: Int = 180,
    @get:JvmName("getInstructorId_prop")
    @set:JvmName("setInstructorId_prop")
    var instructorId: String? = null
) {
    /**
     * Internal [TimeSlot] object used for structured time management.
     */
    private var timeSlot= TimeSlot()


    init {
        when(slot) {
            1 -> timeSlot = TimeSlot.MORNING.value
            2 -> timeSlot = TimeSlot.AFTERNOON.value
            3 -> timeSlot = TimeSlot.EVENING.value
            else -> timeSlot = TimeSlot()
        }
    }


    /** @return The exam's unique ID or an empty string if null. */
    fun getExamID(): String = examID ?: ""

    /** @param id The room identifier to set for this exam. */
    fun setRoomID(id: String) {
        roomID = id
    }

    /** @return The room identifier or an empty string if null. */
    fun getRoomID(): String = roomID ?: ""

    /** @param examName The name or course code to set for this exam. */
    fun setName(examName: String) {
        name = examName
    }

    /** @return The exam name or an empty string if null. */
    fun getName(): String = name ?: ""


    /** @return The integer representation of the time slot (1, 2, or 3). */
    fun getSlotInt(): Int = slot ?: 0

    /** @return The [TimeSlot] enum value corresponding to the exam's slot. */
    fun getSlot(): TimeSlot = intToTimeSlot(slot ?: 0)


    /**
     * Converts an integer slot ID to a [TimeSlot] object.
     * @param slot The integer slot ID.
     * @return The corresponding [TimeSlot].
     */
    fun intToTimeSlot(slot: Int ): TimeSlot {
        return when (slot) {
            1 -> TimeSlot.MORNING.value
            2 -> TimeSlot.AFTERNOON.value
            3 -> TimeSlot.EVENING.value
            else -> timeSlot
        }
    }

    /** @param day The date string (e.g., "MM/dd/yyyy") to set. */
    fun setDateStr(day: String) {
        date = day
    }

    /** @return The scheduled date or a default placeholder. */
    fun getDate(): String = date ?: "00/00/0000"

    /** @param minutes The duration of the exam in minutes. */
    fun setDurationMinutes(minutes: Int) {
        durationMinutes = minutes
    }

    /** @return The duration of the exam in minutes. */
    fun getDurationMinutes(): Int = durationMinutes

    /**
     * Replaces or initializes the proctor list with the provided IDs.
     * @param proctors The list of proctor IDs to assign.
     */
    fun setProctors(proctors: ArrayList<String>) {
        if (proctorIDList == null) {
            proctorIDList = ArrayList()
        }
        proctorIDList!!.addAll(proctors)
    }

    /**
     * Adds a single proctor to the exam assignment.
     * @param proctor The ID of the proctor to add.
     */
    fun addProctor(proctor: String) {
        if (proctorIDList == null) {
            proctorIDList = ArrayList()
        }
        proctorIDList!!.add(proctor)
    }

    /** @return The list of proctor IDs assigned to this exam. */
    fun getProctors(): ArrayList<String> {
        if (proctorIDList == null) {
            proctorIDList = ArrayList()
        }
        return proctorIDList!!
    }

    /** @return The unique ID of the instructor, or an empty string if null. */
    fun getInstructorId(): String = instructorId ?: ""
}