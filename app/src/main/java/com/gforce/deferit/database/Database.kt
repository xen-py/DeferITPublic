package com.gforce.deferit.database

import com.gforce.deferit.objects.DeferralSlot
import com.gforce.deferit.objects.Notification
import com.gforce.deferit.objects.University
import com.gforce.deferit.screens.TimeSlot
import com.google.firebase.Firebase
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Singleton object that serves as the primary interface for all Firebase Realtime Database operations.
 *
 * This object provides high-level methods for managing users, universities, deferral requests,
 * scheduling slots, and notifications. It supports both callback-based and coroutine-based
 * (suspend) functions for asynchronous data access.
 */
object Database {
    /** The root reference to the Firebase Realtime Database. */
    val database: DatabaseReference = Firebase.database.reference
    private val usersRef = database.child("users")
    private val userIdMapRef = database.child("user_id_map")
    private val universitiesRef = database.child("universities")
    private val deferralRequestsRef = database.child("deferral_requests")
    private val deferralSlotsRef = database.child("deferral_slots")

    /**
     * Sanitizes a string key for use in Firebase (removing characters like '.', '#', '$', '[', ']').
     * @param key The original key string.
     * @return The sanitized key string.
     */
    private fun sanitizeKey(key: String): String {
        return key.replace(Regex("[.#$\\[\\]]"), "_")
    }

    //******************UNIVERSITIES****************//

    private fun addUniversity(university: University, onComplete: (Boolean) -> Unit) {
        val universityId = database.child("universities").push().key
        if (universityId != null) {
            university.setUniversityID(universityId)
            universitiesRef.child(universityId).setValue(university)
                .addOnCompleteListener { task ->
                    onComplete(task.isSuccessful)
                }
        } else {
            onComplete(false)
        }
    }

    private fun getUniversity(universityId: String, onResult: (University?) -> Unit) {
        universitiesRef.child(universityId).get()
            .addOnSuccessListener { snapshot ->
                val uni = snapshot.getValue(University::class.java)
                onResult(uni)
            }.addOnFailureListener {
                onResult(null)
            }
    }


    //******************USERS****************//

    private fun addUser(userId: String, user: User, onComplete: (Boolean) -> Unit) {
        usersRef.child(userId).setValue(user)
            .addOnCompleteListener { task ->
                onComplete(task.isSuccessful)
            }
    }

    /**
     * A "Universal Finder" that searches for a user by multiple identifiers.
     *
     * It checks:
     * 1. Direct database key (usually the Firebase UID).
     * 2. The `uuid` field.
     * 3. The `email` field (case-insensitive).
     * 4. The `username` field (case-insensitive).
     *
     * @param identifier The string to search for (UID, email, username, etc.).
     * @return A Pair containing the [DatabaseKey, UserObject], or null if no match is found.
     */
    suspend fun findUserRobust(identifier: String): Pair<String, User>? {
        if (identifier.isEmpty()) return null
        return suspendCancellableCoroutine { continuation ->
            // 1. Try direct key lookup
            usersRef.child(identifier).get().addOnSuccessListener { direct ->
                if (direct.exists()) {
                    val u = direct.getValue(User::class.java)
                    if (u != null) { continuation.resume(Pair(identifier, u)); return@addOnSuccessListener }
                }
                usersRef.get().addOnSuccessListener { allSnapshot ->
                    val match = allSnapshot.children.find {
                        it.child("uuid").value?.toString() == identifier ||
                                it.child("email").value?.toString()?.equals(identifier, ignoreCase = true) == true ||
                                it.child("username").value?.toString()?.equals(identifier, ignoreCase = true) == true
                    }
                    if (match != null) {
                        continuation.resume(Pair(match.key!!, match.getValue(User::class.java)!!))
                    } else {
                        continuation.resume(null)
                    }
                }.addOnFailureListener { continuation.resume(null) }
            }.addOnFailureListener { continuation.resume(null) }
        }
    }


    /**
     * Fetches all registered users from the database.
     * @param onResult Callback invoked with the list of [User] objects.
     */
    fun getAllUsers(onResult: (List<User>) -> Unit) {
        val users = mutableListOf<User>()
        usersRef.get().addOnSuccessListener { snapshot ->
            snapshot.children.forEach {
                val user = it.getValue(User::class.java)
                if (user != null) {
                    users.add(user)
                }
            }
            onResult(users)
        }
    }

    /** Suspendable version of [getAllUsers]. */
    suspend fun getAllUsersSimple(): List<User> {
        return suspendCancellableCoroutine { continuation ->
            getAllUsers { users ->
                continuation.resume(users)
            }
        }
    }

    /**
     * Updates a specific field of a user record.
     *
     * Valid field indices:
     * 1: username, 2: password, 3: email, 4: first, 5: last, 6: uuid,
     * 7: phone, 8: availability, 9: universityId, 10: deferrals, 11: deniedDefferrals, 12: examList
     *
     * @param userId The database key of the user.
     * @param field The integer index representing the field to update.
     * @param newValue The new value to store in the field.
     * @param onResult Callback invoked with the success status.
     */
    fun updateUser(
        userId: String,
        field: Int,
        newValue: Any,
        onResult: (Boolean?) -> Unit
    ) {
        val validFields = arrayOf(
            "username", "password", "email", "first", "last", "uuid",
            "phone", "availability", "universityId", "deferrals", "deniedDefferrals", "examList"
        )

        if (field < 1 || field > validFields.size) {
            onResult(false)
            return
        }
        val child = validFields[field - 1]

        usersRef.child(userId).child(child).setValue(newValue)
            .addOnCompleteListener { task ->
                onResult(task.isSuccessful)
            }
    }


    /** Suspendable version of [updateUser]. */
    suspend fun updateUserSimple(userId: String, field: Int, newValue: Any): Boolean? {
        return suspendCancellableCoroutine { continuation ->
            updateUser(userId, field, newValue) { success ->
                continuation.resume(success)
            }
        }
    }

    /** Fetches a user record by their Firebase Authentication UID. */
    suspend fun getUserByFirebaseUid(uid: String) = findUserRobust(uid)
    /** Fetches a user record by their email address. */
    suspend fun getUserByEmail(email: String) = findUserRobust(email)
    /** Fetches just the [User] object for a given ID. */
    suspend fun getUserSimple(id: String) = findUserRobust(id)?.second

    /** Adds or overwrites a user record in the database. */
    suspend fun addUserSimple(userId: String, user:User): Boolean {
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).setValue(user).addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    // --- Deferral Requests ---

    /**
     * Fetches ALL deferral requests across all students.
     * Used by Admin screens for analytics and review.
     */
    suspend fun getAllDeferralRequestsSimple(): List<DeferralRequest> {
        return suspendCancellableCoroutine { continuation ->
            deferralRequestsRef.get().addOnSuccessListener { snapshot ->
                val list = snapshot.children.mapNotNull { it.getValue(DeferralRequest::class.java) }
                continuation.resume(list)
            }.addOnFailureListener {
                continuation.resume(emptyList())
            }
        }
    }

    /**
     * Listens in real-time for changes to the entire list of deferral requests.
     * @param onResult Callback invoked every time the list of requests changes.
     */
    fun listenToAllDeferralRequests(onResult: (List<DeferralRequest>) -> Unit) {
        deferralRequestsRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(DeferralRequest::class.java) }
                onResult(list)
            }
            override fun onCancelled(error: DatabaseError) {
                onResult(emptyList())
            }
        })
    }

    /**
     * Submits a new deferral request.
     *
     * If [request.id] is provided, it updates that record. Otherwise, it generates
     * a new unique ID before saving.
     *
     * @param request The [DeferralRequest] data to save.
     * @return `true` if submission succeeded.
     */
    suspend fun submitDeferralRequestSimple(request: DeferralRequest): Boolean {
        return suspendCancellableCoroutine { continuation ->
            // If the request already has an ID (pre-generated by caller), write to that key.
            // Otherwise, generate a new push key.
            val ref = if (request.id.isNotEmpty()) {
                deferralRequestsRef.child(request.id)
            } else {
                deferralRequestsRef.push()
            }
            val reqWithId = if (request.id.isNotEmpty()) request else request.copy(id = ref.key ?: "")
            ref.setValue(reqWithId).addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /**
     * Retrieves all requests made by a specific student.
     * @param internalId The database ID of the student.
     */
    suspend fun getDeferralRequestsForStudentSimple(internalId: String): List<DeferralRequest>? {
        return suspendCancellableCoroutine { continuation ->
            deferralRequestsRef.get().addOnSuccessListener { snapshot ->
                val list = snapshot.children.mapNotNull { it.getValue(DeferralRequest::class.java) }
                    .filter { it.studentId == internalId }
                continuation.resume(list)
            }.addOnFailureListener {
                continuation.resume(null)
            }
        }
    }

    /**
     * Retrieves all requests that require review by a specific faculty member.
     * @param facultyId The database ID of the faculty member.
     */
    suspend fun getPendingDeferralRequestsForFacultySimple(facultyId: String): List<DeferralRequest>? {
        return suspendCancellableCoroutine { continuation ->
            deferralRequestsRef.get().addOnSuccessListener { snapshot ->
                val list = snapshot.children.mapNotNull { it.getValue(DeferralRequest::class.java) }
                    .filter { it.facultyId == facultyId || it.originalInstructorId == facultyId }
                continuation.resume(list)
            }.addOnFailureListener {
                continuation.resume(null)
            }
        }
    }

    /**
     * Updates the status and comments for an existing deferral request.
     * @param requestId The ID of the request to update.
     * @param status The new status string (e.g., "APPROVED").
     * @param comments The review comments from the faculty.
     */
    suspend fun updateDeferralRequestStatusSimple(requestId: String, status: String, comments: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            val updates = mapOf("status" to status, "facultyComments" to comments)
            deferralRequestsRef.child(requestId).updateChildren(updates).addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }
    // --- Deferral Slots ---

    /** Adds or updates a scheduled deferral session slot. */
    suspend fun addDeferralSlotSimple(slot: DeferralSlot): Boolean {
        return suspendCancellableCoroutine { continuation ->
            val ref = if (slot.id.isEmpty()) deferralSlotsRef.push() else deferralSlotsRef.child(slot.id)
            val slotWithId = slot.copy(id = ref.key ?: "")
            ref.setValue(slotWithId).addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /**
     * Retrieves all scheduled deferral slots for a given university.
     * @param universityId The university ID.
     */
    suspend fun getDeferralSlotsSimple(universityId: String = "Grant MacEwan University"): List<DeferralSlot>? {
        return suspendCancellableCoroutine { continuation ->
            deferralSlotsRef.get().addOnSuccessListener { snapshot ->
                val slots = snapshot.children.mapNotNull { it.getValue(DeferralSlot::class.java) }
                    .filter { it.universityId == universityId }
                continuation.resume(slots)
            }.addOnFailureListener {
                continuation.resume(null)
            }
        }

    }

    /** Fetches a single [DeferralSlot] by its ID. */
    suspend fun getDeferralSlotSimple(slotId: String): DeferralSlot? {
        return suspendCancellableCoroutine { continuation ->
            deferralSlotsRef.child(slotId).get().addOnSuccessListener {
                continuation.resume(it.getValue(DeferralSlot::class.java))
            }.addOnFailureListener {
                continuation.resume(null)
            }
        }
    }


    /**
     * Links an approved request, its exam, and the original instructor to a specific deferral slot's roster.
     *
     * @param slotId The ID of the target deferral slot.
     * @param requestId The ID of the approved deferral request.
     * @param examId The course code or name of the exam.
     * @param instructorId The ID of the original course instructor.
     */
    suspend fun addRequestToSlotRosterSimple(
        slotId: String,
        requestId: String,
        examId: String,
        instructorId: String
    ): Boolean {
        val slot = getDeferralSlotSimple(slotId) ?: return false
        val updatedApprovedIds = slot.approvedRequestIds.toMutableList().apply { if (!contains(requestId)) add(requestId) }
        val updatedExamsToPrint = slot.examsToPrint.toMutableList().apply { if (!contains(examId)) add(examId) }
        val updatedInstructorIds = slot.instructorContactIds.toMutableList().apply { if (!contains(instructorId)) add(instructorId) }

        val updatedSlot = slot.copy(
            approvedRequestIds = updatedApprovedIds,
            examsToPrint = updatedExamsToPrint,
            instructorContactIds = updatedInstructorIds
        )
        return addDeferralSlotSimple(updatedSlot)
    }

    // --- University ---

    /** Adds a new [University] record. */
    suspend fun addUniversitySimple(university: University): Boolean {
        return suspendCancellableCoroutine { continuation ->
            val key = sanitizeKey(university.name ?: "Unknown")
            universitiesRef.child(key).setValue(university).addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /** Fetches university details using its name as the lookup key. */
    suspend fun getUniversitySimple(universityId: String = "Grant MacEwan University"): University? {
        return suspendCancellableCoroutine { continuation ->
            universitiesRef.child(sanitizeKey(universityId)).get().addOnSuccessListener {
                continuation.resume(it.getValue(University::class.java))
            }.addOnFailureListener { continuation.resume(null) }
        }
    }

    //******************AVAILABILITY****************//


    /** Sets the start date for a proctor's availability range. */
    suspend fun setStartDateSimple(userId: String, date: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).child("availability").child("startDate").setValue(date)
                .addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /** Sets the end date for a proctor's availability range. */
    suspend fun setEndDateSimple(userId: String, date: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).child("availability").child("endDate").setValue(date)
                .addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /** Fetches the start date of a user's availability. */
    suspend fun getStartDateSimple(userId: String): String? {
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).child("availability").child("startDate").get()
                .addOnSuccessListener { continuation.resume(it.getValue(String::class.java)) }
                .addOnFailureListener { continuation.resume(null) }
        }
    }

    /** Fetches the end date of a user's availability. */
    suspend fun getEndDateSimple(userId: String): String? {
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).child("availability").child("endDate").get()
                .addOnSuccessListener { continuation.resume(it.getValue(String::class.java)) }
                .addOnFailureListener { continuation.resume(null) }
        }
    }

    /**
     * Updates the specific time slots for a proctor's availability.
     * @param userId The ID of the user.
     * @param availability A map of "MM/dd/yyyy" dates to a list of [TimeSlot]s.
     */
    suspend fun setUserAvailabilitySimple(
        userId: String,
        availability: Map<String, List<TimeSlot>>
    ): Boolean {
        return suspendCancellableCoroutine { continuation ->
            // Store under "slots" to separate from startDate and endDate
            usersRef.child(userId).child("availability").child("slots").setValue(availability)
                .addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /** Comprehensive update of a user's availability range and specific slots. */
    suspend fun setFullAvailabilitySimple(
        userId: String,
        startDate: String,
        endDate: String,
        slots: Map<String, List<TimeSlot>>
    ): Boolean {
        val availabilityData = mapOf(
            "startDate" to startDate,
            "endDate" to endDate,
            "slots" to slots
        )
        return updateUserSimple(userId, 8, availabilityData) ?: false
    }

    /** Adds a single [TimeSlot] to a user's existing availability on a specific day. */
    suspend fun addAvailabilitySimple(userId: String, day: String, slot: TimeSlot): Boolean {
        val currentAvail = getUserAvailabilitySimple(userId) ?: mutableMapOf()
        val daySlots = currentAvail[day]?.toMutableList() ?: mutableListOf()
        daySlots.add(slot)
        currentAvail[day] = daySlots
        return setUserAvailabilitySimple(userId, currentAvail)
    }

    /** Fetches the detailed slot availability map for a user. */
    suspend fun getUserAvailabilitySimple(userId: String): MutableMap<String, List<TimeSlot>>? {
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).child("availability").child("slots").get()
                .addOnSuccessListener { snapshot ->
                    if (!snapshot.exists()) {
                        continuation.resume(null)
                        return@addOnSuccessListener
                    }
                    val availability = mutableMapOf<String, List<TimeSlot>>()
                    snapshot.children.forEach { daySnapshot ->
                        val day = daySnapshot.key ?: return@forEach
                        val slots = daySnapshot.children.mapNotNull { it.getValue(TimeSlot::class.java) }
                        availability[day] = slots
                    }
                    continuation.resume(availability)
                }.addOnFailureListener {
                    continuation.resume(null)
                }
        }
    }

    /*********************Notifications***********************/

    /** Retrieves all in-app notifications for a user via callback. */
    fun getNotificationsFromDatabase(userId: String,
                                     onResult : (ArrayList<Notification>) -> Unit){
        usersRef.child(userId).child("notifications").get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()){
                    onResult(ArrayList())
                }else {
                    val notifs = snapshot.children.mapNotNull { it.getValue(Notification::class.java) }
                    onResult(ArrayList(notifs))
                }
            }.addOnFailureListener {
                onResult(ArrayList())
            }
    }

    /** Suspendable version of [getNotificationsFromDatabase]. */
    suspend fun getNotificationsFromDatabaseSimple(userId: String): ArrayList<Notification> {
        return suspendCancellableCoroutine { continuation ->
            getNotificationsFromDatabase(userId) { notifs ->
                continuation.resume(notifs)
            }
        }
    }

    /** Appends a new [Notification] to the user's list in the database. */
    suspend fun addNotificationToDatabase(userId: String,
                                          notif: Notification):Boolean{
        if(!userExistsSimple(userId)){
            return false
        }
        val notifs = getNotificationsFromDatabaseSimple(userId)
        if (notifs.contains(notif)) return false
        notifs.add(notif)
        return suspendCancellableCoroutine {  continuation ->
            usersRef.child(userId).child("notifications").setValue(notifs)
                .addOnCompleteListener { task ->
                    continuation.resume( task.isSuccessful)
                }
        }
    }

    /** Removes a specific notification from a user's list. */
    suspend fun removeNotificationFromDatabase(userId: String,
                                               notif: Notification):Boolean{
        val list = getNotificationsFromDatabaseSimple(userId)
        list.remove(notif)
        return suspendCancellableCoroutine { continuation ->
            usersRef.child(userId).child("notifications").setValue(list)
                .addOnCompleteListener { task ->
                    continuation.resume(task.isSuccessful)
                }.addOnFailureListener {
                    continuation.resume(false )
                }
        }
    }

    /** Sets up a real-time listener for a user's notifications. */
    fun notificationConstantUpdateListener(userId: String,
                                           onResult: (ArrayList<Notification>) -> Unit){
        usersRef.child(userId).child("notifications").addChildEventListener(object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                onResult(ArrayList())
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                onResult(ArrayList())
            }

            override fun onChildRemoved(snapshot: DataSnapshot) {
                onResult(ArrayList())
            }

            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {
                onResult(ArrayList())
            }
            override fun onCancelled(error: DatabaseError) {
                onResult(ArrayList())
            }
        })
        getNotificationsFromDatabase(userId,onResult)
        return

    }

    /** Internal utility listener for notification updates. */
    fun notificationConstantUpdateListenerSimple(userId: String,
                                                 onResult: (ArrayList<Notification>) -> Unit){
        usersRef.child(userId).child("notifications").addChildEventListener(object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                onResult(ArrayList())
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                onResult(ArrayList())
            }
            override fun onChildRemoved(snapshot: DataSnapshot) {
                onResult(ArrayList())
            }
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {
                onResult(ArrayList())
            }
            override fun onCancelled(error: DatabaseError) {
                onResult(ArrayList())
            }
        })
        notificationConstantUpdateListener(userId,onResult)
        return

    }

    /** Replaces an old notification with a new one (used for updating read/unread status). */
    suspend fun replaceNotification(userId: String, old: Notification, new: Notification):Boolean{
        return if(removeNotificationFromDatabase(userId,old) ){
            addNotificationToDatabase(userId,new)
        }else{
            false
        }
    }

    //******************USERNAME ID MAPPING****************//

    /** Fetches the entire map of username hashes to user IDs. */
    fun loadUsernameIdMappings(onResult: (Map<String, String>?) -> Unit) {
        userIdMapRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    val map = mutableMapOf<String, String>()
                    snapshot.children.forEach {
                        val key = it.key
                        val value = it.value?.toString()
                        if (key != null && value != null) {
                            map[key] = value
                        }
                    }
                    onResult(map)
                } else {
                    onResult(null)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                onResult(null)
            }
        })
    }

    /** Suspendable version of [loadUsernameIdMappings]. */
    suspend fun loadUsernameIdMappingsSimple(): Map<String, String>? {
        return suspendCancellableCoroutine { continuation ->
            loadUsernameIdMappings { map ->
                continuation.resume(map)
            }
        }
    }

    /** Saves a mapping between a hashed username and a user's database ID. */
    suspend fun saveUsernameIdMappingSimple(usernameHash: String, userId: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            userIdMapRef.child(usernameHash).setValue(userId)
                .addOnCompleteListener { continuation.resume(it.isSuccessful) }
        }
    }

    /** Checks if a user exists in the database. */
    suspend fun userExistsSimple(id: String) = findUserRobust(id) != null

}