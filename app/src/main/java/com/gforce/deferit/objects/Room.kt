package com.gforce.deferit.objects

import com.gforce.deferit.database.User

/**
 * Represents a physical or virtual room where exams are conducted.
 *
 * A room manages its capacity, the list of proctors assigned to it, and the list
 * of exams scheduled within it.
 *
 * @property capacity Maximum number of students the room can accommodate.
 * @property roomID Unique name or identifier for the room (e.g., "7-202").
 * @property proctorList List of [User] objects assigned as proctors for this room.
 * @property examList List of [Exam] objects scheduled in this room.
 * @property slotAmount The number of time slots available in this room.
 */
data class Room (
    @get:JvmName("getCapacity_prop")
    @set:JvmName("setCapacity_prop")
    var capacity: Int? = null,
    @get:JvmName("getRoomID_prop")
    @set:JvmName("setRoomID_prop")
    var roomID: String? = null,
    var proctorList: ArrayList<User>? = null,
    var examList: ArrayList<Exam>? = null,
    @get:JvmName("getSlotAmount_prop")
    @set:JvmName("setSlotAmount_prop")
    var slotAmount: Int? = null
) {

    /** @param id The room's identifier. */
    fun setRoomID(id: String) {
        roomID = id
    }

    /** @return The room's identifier or an empty string. */
    fun getRoomID(): String = roomID ?: ""


    /** @param proctors A list of proctors to assign to this room. */
    fun setProctors(proctors: ArrayList<User>) {
        if (proctorList == null) {
            proctorList = ArrayList()
        }
        proctorList!!.addAll(proctors)
    }

    /** @param proctor A single proctor to add to the room's roster. */
    fun addProctor(proctor: User) {
        if (proctorList == null) {
            proctorList = ArrayList()
        }
        proctorList!!.add(proctor)
    }


    /** @return The list of proctors assigned to this room. */
    fun getProctors(): ArrayList<User> {
        if (proctorList == null) {
            proctorList = ArrayList()
        }
        return proctorList!!
    }

    /** @param exams A list of exams to schedule in this room. */
    fun setExams(exams: ArrayList<Exam>) {
        if (examList == null) {
            examList = ArrayList()
        }
        examList!!.addAll(exams)
    }

    /** @param exam A single exam to add to the room's schedule. */
    fun addExam(exam: Exam) {
        if (examList == null) {
            examList = ArrayList()
        }
        examList!!.add(exam)
    }

    /** @return The list of exams scheduled in this room. */
    fun getExams(): ArrayList<Exam> {
        if (examList == null) {
            examList = ArrayList()
        }
        return examList!!
    }

    /** @param cap The seating capacity of the room. */
    fun setCapacity(cap: Int) {
        capacity = cap
    }


    /** @return The seating capacity or -1 if not set. */
    fun getCapacity(): Int = capacity ?: -1

    /** @param amount The number of available slots. */
    fun setSlotAmount(amount: Int) {
        slotAmount = amount
    }

    /** @return The number of available slots or 0 if not set. */
    fun getSlotAmount(): Int = slotAmount ?: 0
}
