package com.gforce.deferit.database

import com.gforce.deferit.objects.Exam
import kotlin.jvm.JvmName

/**
 * Represents a user within the DeferIT system.
 *
 * This class is designed for Firebase Realtime Database deserialization, providing
 * null default values to ensure a no-argument constructor is available.
 *
 * @property username The unique username chosen by the user.
 * @property password The user's account password (hashed in production).
 * @property email The user's primary email address.
 * @property first The user's first name.
 * @property last The user's last name.
 * @property phone The user's contact phone number.
 * @property examList A list of [Exam] objects the user is currently enrolled in or proctoring.
 * @property uuid The unique Firebase Authentication identifier.
 * @property availability Flexible storage for the user's availability schedule (usually a Map).
 * @property universityId The identifier of the university the user belongs to.
 * @property deferrals A list of IDs for approved deferral requests.
 * @property deniedDefferrals A list of IDs for denied deferral requests.
 */
class User (
    var username: String? = null,
    var password: String? = null,
    var email: String? = null,
    var first: String? = null,
    var last: String? = null,
    var phone: String? = null,
    var examList: ArrayList<Exam>? = null,
    var uuid: String? = null,

    @get:JvmName("getAvailability_prop")
    @set:JvmName("setAvailability_prop")
    var availability: Any? = null,

    var universityId: String? = null,

    @get:JvmName("getDeferrals_prop")
    @set:JvmName("setDeferrals_prop")
    var deferrals: ArrayList<String>? = null,

    @get:JvmName("getDeniedDeferrals_prop")
    @set:JvmName("setDeniedDeferrals_prop")
    var deniedDefferrals: ArrayList<String>? = null
) {

    /**
     * Adds an exam to the user's exam list.
     * @param exam The [Exam] to be added.
     */
    fun addExam(exam: Exam) {
        if (examList == null) {
            examList = ArrayList()
        }
        examList?.add(exam)
    }

    /**
     * Retrieves the user's list of exams.
     * @return An [ArrayList] of [Exam] objects.
     */
    fun getExams(): ArrayList<Exam> {
        if (examList == null) {
            examList = ArrayList()
        }
        return examList!!
    }

    /**
     * Returns the full name of the user.
     * @return A trimmed string containing the first and last name.
     */
    fun getName(): String = "${first ?: ""} ${last ?: ""}".trim()

    /** @param avail The new availability data. */
    fun setAvailability(avail: Any?) {
        this.availability = avail
    }

    /** @return The user's current availability data. */
    fun getAvailability(): Any? = availability

    /** @param id The university identifier string. */
    fun setUniversityIdStr(id: String) {
        this.universityId = id
    }

    /** @return The university identifier or null if not set. */
    fun getUniversityIdStr(): String? {
        return this.universityId
    }

    /** @param deferrals A list of approved deferral IDs to set or add to the current list. */
    fun setDeferrals(deferrals: ArrayList<String>) {
        if (this.deferrals == null) {
            this.deferrals = ArrayList()
        }
        this.deferrals!!.addAll(deferrals)
    }

    /** @param deferral An approved deferral ID to add. */
    fun addDeferral(deferral: String) {
        if (this.deferrals == null) {
            this.deferrals = ArrayList()
        }
        this.deferrals!!.add(deferral)
    }

    /** @return The list of IDs for approved deferrals. */
    fun getDeferralList(): ArrayList<String> {
        if (this.deferrals == null) {
            this.deferrals = ArrayList()
        }
        return this.deferrals!!
    }

    /** @param deniedDeferrals A list of denied deferral IDs to set or add. */
    fun setDeniedDeferrals(deniedDeferrals: ArrayList<String>) {
        if (this.deniedDefferrals == null) {
            this.deniedDefferrals = ArrayList()
        }
        this.deniedDefferrals!!.addAll(deniedDeferrals)
    }

    /** @param deniedDeferral A denied deferral ID to add. */
    fun addDeniedDeferral(deniedDeferral: String) {
        if (this.deniedDefferrals == null) {
            this.deniedDefferrals = ArrayList()
        }
        this.deniedDefferrals!!.add(deniedDeferral)
    }

    /** @return The list of IDs for denied deferrals. */
    fun getDeniedDeferrals(): ArrayList<String> {
        if (deniedDefferrals == null) {
            deniedDefferrals = ArrayList()
        }
        return deniedDefferrals!!
    }
}
