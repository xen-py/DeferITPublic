package com.gforce.deferit.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.DeferralRequest
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import com.gforce.deferit.database.UserID
import com.gforce.deferit.objects.Exam
import com.gforce.deferit.objects.DeferralSlot
import com.gforce.deferit.objects.NotifManager
import com.gforce.deferit.objects.Notification
import com.gforce.deferit.objects.RequestManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * ViewModel responsible for managing the state and logic of the Exam Deferral process.
 *
 * This includes loading available exams for a student, handling form input for new requests,
 * managing the submission process to Firebase, and handling faculty reviews.
 */
class DeferralViewModel : ViewModel() {

    // Form State
    /** The exam currently selected for deferral. */
    val selectedExam = MutableStateFlow<Exam?>(null)
    /** The ID of the selected deferral slot. */
    val selectedSlotId = MutableStateFlow("")
    /** The date of the selected deferral slot. */
    val selectedDate = MutableStateFlow("")
    /** The type (Morning/Afternoon/Evening) of the selected slot. */
    val selectedSlotType = MutableStateFlow(-1)
    /** The ID of the proctor for the selected slot. */
    val selectedProctorId = MutableStateFlow("")
    /** The category of the reason for deferral (e.g., "Medical"). */
    val reasonCategory = MutableStateFlow("")
    /** Additional text details provided by the student. */
    val additionalDetails = MutableStateFlow("")
    /** URI of the supporting document uploaded by the student. */
    val supportingDocumentUri = MutableStateFlow<android.net.Uri?>(null)
    /** Original filename of the supporting document. */
    val supportingDocumentName = MutableStateFlow("")

    private val _submissionStatus = MutableStateFlow<SubmissionStatus>(SubmissionStatus.Idle)
    /** Observable state of the current submission process. */
    val submissionStatus: StateFlow<SubmissionStatus> = _submissionStatus

    private val _availableExams = MutableStateFlow<List<Exam>>(emptyList())
    /** List of exams available for the student to select from. */
    val availableExams: StateFlow<List<Exam>> = _availableExams

    private val _availableSlots = MutableStateFlow<List<DeferralSlot>>(emptyList())
    /** List of scheduled deferral windows provided by the university. */
    val availableSlots: StateFlow<List<DeferralSlot>> = _availableSlots

    private val _isExamsLoading = MutableStateFlow(false)
    /** Indicates if exams are currently being fetched from the database. */
    val isExamsLoading: StateFlow<Boolean> = _isExamsLoading

    // Student State
    private val _studentRequests = MutableStateFlow<List<DeferralRequest>>(emptyList())
    /** History of deferral requests made by the current student. */
    val studentRequests: StateFlow<List<DeferralRequest>> = _studentRequests

    private val _isStudentRequestsLoading = MutableStateFlow(false)
    /** Indicates if student requests are currently being loaded. */
    val isStudentRequestsLoading: StateFlow<Boolean> = _isStudentRequestsLoading

    // Faculty State
    private val _pendingRequests = MutableStateFlow<List<DeferralRequest>>(emptyList())
    /** List of deferral requests awaiting review by the faculty member. */
    val pendingRequests: StateFlow<List<DeferralRequest>> = _pendingRequests

    private val _isRequestsLoading = MutableStateFlow(false)
    /** Indicates if pending faculty requests are currently being loaded. */
    val isRequestsLoading: StateFlow<Boolean> = _isRequestsLoading


    /**
     * Loads exams from the database.
     *
     * If a [studentId] is provided, it filters the university-wide exams to only show
     * those the student is enrolled in. It also handles Bug 9 by overriding the
     * exam date if a previous deferral for that course was already approved.
     *
     * @param studentId The optional ID of the student to filter exams for.
     * @param universityId The ID of the university to fetch exams from.
     */
    fun loadExams(studentId: String = "", universityId: String = "Grant MacEwan University") {
        viewModelScope.launch {
            _isExamsLoading.value = true
            try {
                val uni = Database.getUniversitySimple(universityId)
                val allUniExams = uni?.getRooms()
                    ?.flatMap { it.getExams() }
                    ?.distinctBy { it.getExamID() }
                    ?: emptyList()

                if (studentId.isEmpty()) {
                    _availableExams.value = allUniExams
                    return@launch
                }

                val result = Database.findUserRobust(studentId)
                val dbUser = result?.second
                val internalId = result?.first ?: ""
                val studentEnrolledExams = dbUser?.getExams() ?: emptyList()

                val currentRequests = Database.getDeferralRequestsForStudentSimple(internalId) ?: emptyList()

                _availableExams.value = allUniExams.filter { uniExam ->
                    studentEnrolledExams.any { enrolled ->
                        enrolled.getExamID().trim().equals(uniExam.getExamID().trim(), ignoreCase = true) ||
                                enrolled.getName().trim().equals(uniExam.getName().trim(), ignoreCase = true)
                    }
                }.map { exam ->
                    // BUG 9 FIX: Override with deferred date if approved
                    val examNameLower = exam.getName().trim().lowercase()
                    val approvedReq = currentRequests.find { req ->
                        val reqCodeLower = req.courseCode.trim().lowercase()
                        req.status == "APPROVED" && (examNameLower.contains(reqCodeLower) || reqCodeLower.contains(examNameLower.substringBefore(" - ")))
                    }
                    if (approvedReq != null) {
                        Exam(exam.getExamID(), exam.getName(), approvedReq.examDate, approvedReq.examSlot, exam.getProctors(), exam.getRoomID(), exam.getDurationMinutes())
                    } else {
                        exam
                    }
                }
            } finally {
                _isExamsLoading.value = false
            }
        }
    }

    /**
     * Fetches all scheduled deferral slots for the given university.
     * @param universityId The identifier of the university.
     */
    fun loadDeferralSlots(universityId: String = "Grant MacEwan University") {
        viewModelScope.launch {
            val slots = Database.getDeferralSlotsSimple(universityId)
            _availableSlots.value = slots ?: emptyList()
        }
    }

    /**
     * Loads the history of deferral requests for a specific student.
     * @param studentId The unique identifier of the student.
     */
    fun loadStudentRequests(studentId: String) {
        viewModelScope.launch {
            if (studentId.isEmpty()) return@launch
            _isStudentRequestsLoading.value = true
            try {
                val result = Database.findUserRobust(studentId)
                val internalId = result?.first ?: studentId
                val requests = Database.getDeferralRequestsForStudentSimple(internalId)
                _studentRequests.value = requests ?: emptyList()
            } finally {
                _isStudentRequestsLoading.value = false
            }
        }
    }

    /**
     * Loads all deferral requests that are pending review for a specific faculty member.
     * @param facultyId The unique identifier of the faculty member.
     */
    fun loadPendingRequests(facultyId: String) {
        viewModelScope.launch {
            if (facultyId.isEmpty()) return@launch
            _isRequestsLoading.value = true
            try {
                // Also try resolving to internal DB key for matching
                val internalId = Database.findUserRobust(facultyId)?.first ?: facultyId
                val requests = Database.getPendingDeferralRequestsForFacultySimple(facultyId)
                // Also include requests matching by internal ID
                val requestsByInternal = if (internalId != facultyId) {
                    Database.getPendingDeferralRequestsForFacultySimple(internalId) ?: emptyList()
                } else emptyList()
                val allRequests = ((requests ?: emptyList()) + requestsByInternal)
                    .distinctBy { it.id }
                _pendingRequests.value = allRequests
            } finally {
                _isRequestsLoading.value = false
            }
        }
    }

    /**
     * Updates the status of a deferral request (Approve/Deny) and adds faculty comments.
     *
     * If approved, it also attempts to add the request to the specific deferral slot's roster.
     *
     * @param requestId The unique ID of the request to update.
     * @param status The new status (e.g., "APPROVED", "DENIED").
     * @param comments Feedback or reasons provided by the faculty.
     * @param onResult Callback function invoked with the success of the update.
     */
    fun updateRequestStatus(requestId: String, status: String, comments: String = "", onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val success = Database.updateDeferralRequestStatusSimple(requestId, status, comments)
            if (success) {
                if (status == "APPROVED") {
                    try {
                        val req = suspendCancellableCoroutine<DeferralRequest?> { cont ->
                            Database.database.child("deferral_requests").child(requestId).get()
                                .addOnSuccessListener { snapshot ->
                                    cont.resume(snapshot.getValue(DeferralRequest::class.java))
                                }
                                .addOnFailureListener { cont.resume(null) }
                        }
                        if (req != null) {
                            val slots = Database.getDeferralSlotsSimple() ?: emptyList()
                            val match = slots.find { it.date == req.examDate && it.slotType == req.examSlot }
                            match?.let {
                                val result = Database.addRequestToSlotRosterSimple(it.id, requestId, req.courseCode, req.originalInstructorId)
                            }
                        }
                    } catch (e: Exception) {
                    }
                }
                _pendingRequests.value = _pendingRequests.value.map { if (it.id == requestId) it.copy(status = status, facultyComments = comments) else it }
            }
            onResult(success)
        }
    }

    /** Sets the [selectedExam] for the current form. */
    fun setExam(exam: Exam) { selectedExam.value = exam }

    /** Sets the [selectedExam] by matching its name against the available exams list. */
    fun setExamByName(name: String) {
        _availableExams.value.find { it.getName().equals(name, ignoreCase = true) }?.let { selectedExam.value = it }
    }

    /** Updates form state based on the selected [DeferralSlot]. */
    fun setDeferralSlot(slot: DeferralSlot) {
        selectedSlotId.value = slot.id
        selectedDate.value = slot.date
        selectedSlotType.value = slot.slotType
        selectedProctorId.value = slot.proctorId
    }

    /** Updates the reason and supporting document information in the form state. */
    fun setReason(category: String, details: String, fileUri: android.net.Uri? = null, fileName: String = "") {
        reasonCategory.value = category
        additionalDetails.value = details
        supportingDocumentUri.value = fileUri
        supportingDocumentName.value = fileName
    }

    /**
     * Validates and submits a new deferral request for the student.
     *
     * Performs checks for:
     * 1. Past exam dates.
     * 2. Collisions (slot already booked).
     * 3. Deferring to the same time/date as the original exam.
     *
     * If validation passes, it uploads any supporting documents to Firebase Storage
     * and records the request in the Realtime Database.
     *
     * @param studentId The unique identifier of the student submitting the request.
     */
    fun submitRequest(studentId: String) {
        val exam = selectedExam.value ?: return
        viewModelScope.launch {
            _submissionStatus.value = SubmissionStatus.Loading
            val result = Database.findUserRobust(studentId)
            val internalId = result?.first ?: studentId
            val studentName = result?.second?.getName()?.takeIf { it.isNotBlank() } ?: "Unknown Student"

            // Past Date Validation: prevent deferring exams that already happened
            try {
                val sdf = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)
                val examDate = sdf.parse(exam.getDate())
                val today = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }.time
                if (examDate != null && examDate.before(today)) {
                    _submissionStatus.value = SubmissionStatus.Error("This exam has already passed and cannot be deferred.")
                    return@launch
                }
            } catch (e: Exception) { /* date parse failed — allow submission */ }

            // Collision Check Logic
            val currentRequests = Database.getDeferralRequestsForStudentSimple(internalId) ?: emptyList()
            val hasCollision = currentRequests.any {
                (it.status == "APPROVED" || it.status == "PENDING") &&
                        it.examDate == selectedDate.value && it.examSlot == selectedSlotType.value
            }

            if (hasCollision) {
                _submissionStatus.value = SubmissionStatus.Error("Collision: Slot already booked.")
                return@launch
            }

            // Check if deferring to the same date and time as the original exam
            if (exam.getDate() == selectedDate.value && exam.getSlotInt() == selectedSlotType.value) {
                _submissionStatus.value = SubmissionStatus.Error("You cannot defer an exam to the same date and time it is already scheduled on.")
                return@launch
            }

            // Resolve the course instructor ID — this is who reviews the deferral
            val courseInstructorId = exam.getInstructorId().ifEmpty { exam.getProctors().firstOrNull() ?: "" }

            val request = DeferralRequest(
                studentId = internalId,
                studentName = studentName,
                courseCode = exam.getName(),
                examType = exam.getName().substringAfterLast(" - ").ifBlank { "" },
                examDate = selectedDate.value,
                examSlot = selectedSlotType.value,
                reasonCategory = reasonCategory.value,
                additionalDetails = additionalDetails.value,
                submittedDate = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date()),
                // facultyId = the course instructor who approves/denies
                facultyId = courseInstructorId,
                // originalInstructorId = same as facultyId (course instructor)
                originalInstructorId = courseInstructorId
            )

            val evaluation = RequestManager.evaluateRequest(request, 10, false)
            val finalRequest = request.copy(status = evaluation.status)

            val requestId = Database.database.child("deferral_requests").push().key ?: ""

            // Upload supporting document if provided
            var documentUrl = ""
            val docUri = supportingDocumentUri.value
            if (docUri != null && requestId.isNotEmpty()) {
                try {
                    val storageRef = com.google.firebase.Firebase.storage.reference
                        .child("deferral_documents/$requestId/${supportingDocumentName.value.ifEmpty { "document" }}")
                    val uploadResult = suspendCancellableCoroutine<Boolean> { cont ->
                        storageRef.putFile(docUri)
                            .addOnSuccessListener { cont.resume(true) }
                            .addOnFailureListener { cont.resume(false) }
                    }
                    if (uploadResult) {
                        documentUrl = suspendCancellableCoroutine<String> { cont ->
                            storageRef.downloadUrl
                                .addOnSuccessListener { uri -> cont.resume(uri.toString()) }
                                .addOnFailureListener { _ -> cont.resume("") }
                        }
                    }
                } catch (e: Exception) { /* upload failed — submit without doc */ }
            }

            // Add document URL to additional details if uploaded
            val finalDetails = if (documentUrl.isNotEmpty()) {
                request.additionalDetails + "\n[Document: $documentUrl]"
            } else request.additionalDetails

            val requestToSubmit = finalRequest.copy(id = requestId, additionalDetails = finalDetails)
            if (Database.submitDeferralRequestSimple(requestToSubmit)) {
                if (evaluation.status == "APPROVED") {
                    Database.addRequestToSlotRosterSimple(selectedSlotId.value, requestId, exam.getName(), request.originalInstructorId)
                }
                _submissionStatus.value = SubmissionStatus.Success(evaluation.status, evaluation.message)
                loadStudentRequests(studentId)
                loadExams(studentId)
            } else {
                _submissionStatus.value = SubmissionStatus.Error("Submission error.")
            }
        }
    }

    /** Resets the submission status to [SubmissionStatus.Idle]. */
    fun resetStatus() { _submissionStatus.value = SubmissionStatus.Idle }

    /** Clears all input fields in the deferral request form. */
    fun clearForm() {
        selectedExam.value = null
        selectedSlotId.value = ""
        selectedDate.value = ""
        selectedSlotType.value = -1
        selectedProctorId.value = ""
        supportingDocumentUri.value = null
        supportingDocumentName.value = ""
        _submissionStatus.value = SubmissionStatus.Idle
    }

    /** Sends an in-app notification to the proctor assigned to the selected slot. */
    suspend fun sendSuccessNotificationToProctor() {
        val notif = Notification("Deferral Update", "A student has deferred into your exam!", status = "NEW")
        val pair = Database.findUserRobust(selectedProctorId.value)
        if (pair != null) {
            val uid = UserID.getUserId(pair.second.username!!)
            NotifManager.addNotificationToDatabase(uid, notif)
        }
    }

    /** Sends an in-app notification to the student confirming successful deferral. */
    suspend fun sendSuccessNotificationToStudent(studentID: String) {
        val notif = Notification("Deferral Update", "Deferral successful!", status = "NEW")
        val pair = Database.findUserRobust(studentID)
        if (pair != null) {
            val uid = UserID.getUserId(pair.second.username!!)
            NotifManager.addNotificationToDatabase(uid, notif)
        }
    }

    /** Sends an in-app notification to the student informing them that the deferral was not approved. */
    suspend fun sendFailedDeferralNotification(studentID: String) {
        val notif = Notification("Deferral Update", "Deferral was not approved.", status = "NEW")
        val pair = Database.findUserRobust(studentID)
        if (pair != null) {
            val uid = UserID.getUserId(pair.second.username!!)
            NotifManager.addNotificationToDatabase(uid, notif)
        }
    }
}


/**
 * Sealed class representing the possible states of a deferral request submission.
 */
sealed class SubmissionStatus {
    /** Initial state or state after a reset. */
    object Idle : SubmissionStatus()
    /** State while the request is being processed (e.g., uploading files). */
    object Loading : SubmissionStatus()
    /** State after a successful submission. Includes the final status and a message. */
    data class Success(val status: String, val message: String) : SubmissionStatus()
    /** State if the submission failed or was rejected by validation. */
    data class Error(val message: String) : SubmissionStatus()
}