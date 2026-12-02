package com.gforce.deferit

import com.gforce.deferit.database.DeferralRequest
import com.gforce.deferit.database.User
import com.gforce.deferit.objects.DeferralSlot
import com.gforce.deferit.objects.Exam
import com.gforce.deferit.objects.RequestManager
import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.*

/**
 * Unit tests for DeferIt business logic.
 * Tests cover: RequestManager evaluation rules, DeferralRequest model,
 * DeferralSlot capacity logic, Exam model, and User model.
 *
 * Run with: ./gradlew test
 */
class RequestManagerTest {

    // ========================================================================
    // Helper: create a future date string N days from today
    // ========================================================================
    private fun daysFromNow(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return SimpleDateFormat("MM/dd/yyyy", Locale.US).format(cal.time)
    }

    private fun makeRequest(
        reason: String = "Medical",
        examDate: String = daysFromNow(14),
        courseCode: String = "CMPT 395 - Software Engineering",
        studentId: String = "student-001",
        status: String = "PENDING"
    ) = DeferralRequest(
        id = "req-001",
        studentId = studentId,
        studentName = "Test Student",
        courseCode = courseCode,
        examType = "Final",
        examDate = examDate,
        examSlot = 1,
        reasonCategory = reason,
        additionalDetails = "",
        status = status,
        facultyId = "faculty-001",
        originalInstructorId = "instructor-001"
    )

    // ========================================================================
    // RequestManager.evaluateRequest() Tests
    // ========================================================================

    @Test
    fun `religious reason auto-approves when capacity available and no prior deferrals`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("APPROVED", result.status)
        assertTrue(result.message.contains("Religious"))
    }

    @Test
    fun `medical reason goes to pending for manual verification`() {
        val request = makeRequest(reason = "Medical", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
        assertTrue(result.message.contains("Medical"))
    }

    @Test
    fun `bereavement reason goes to pending for sensitivity review`() {
        val request = makeRequest(reason = "Bereavement", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
        assertTrue(result.message.contains("Sensitivity"))
    }

    @Test
    fun `emergency reason goes to pending`() {
        val request = makeRequest(reason = "Emergency", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
    }

    @Test
    fun `unknown reason defaults to pending`() {
        val request = makeRequest(reason = "Other", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
        assertTrue(result.message.contains("proctor review"))
    }

    @Test
    fun `zero capacity auto-rejects regardless of reason`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 0, false)
        assertEquals("REJECTED", result.status)
        assertTrue(result.message.contains("full capacity"))
    }

    @Test
    fun `negative capacity auto-rejects`() {
        val request = makeRequest(reason = "Medical", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, -1, false)
        assertEquals("REJECTED", result.status)
    }

    @Test
    fun `previous deferral forces pending review even for religious`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, true)
        assertEquals("PENDING", result.status)
        assertTrue(result.message.contains("already been deferred"))
    }

    @Test
    fun `exam within 7 days forces pending even for religious`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(3))
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
        assertTrue(result.message.contains("less than 7 days"))
    }

    @Test
    fun `exam exactly 7 days away is not flagged as urgent`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(7))
        val result = RequestManager.evaluateRequest(request, 10, false)
        // 7 days is not < 7, so it should auto-approve for religious
        assertEquals("APPROVED", result.status)
    }

    @Test
    fun `capacity check takes priority over all other rules`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 0, false)
        assertEquals("REJECTED", result.status)
        // Even religious with plenty of time gets rejected if no capacity
    }

    @Test
    fun `previous deferral check takes priority over reason category`() {
        val request = makeRequest(reason = "Religious", examDate = daysFromNow(14))
        val result = RequestManager.evaluateRequest(request, 10, true)
        assertEquals("PENDING", result.status)
        // Previous deferral overrides the auto-approve for religious
    }

    @Test
    fun `empty exam date flags for review`() {
        val request = makeRequest(reason = "Religious", examDate = "")
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
    }

    @Test
    fun `invalid exam date format flags for review`() {
        val request = makeRequest(reason = "Religious", examDate = "not-a-date")
        val result = RequestManager.evaluateRequest(request, 10, false)
        assertEquals("PENDING", result.status)
    }
}

class DeferralRequestTest {

    @Test
    fun `isReviewed returns true for APPROVED status`() {
        val req = DeferralRequest(status = "APPROVED")
        assertTrue(req.isReviewed())
    }

    @Test
    fun `isReviewed returns true for DENIED status`() {
        val req = DeferralRequest(status = "DENIED")
        assertTrue(req.isReviewed())
    }

    @Test
    fun `isReviewed returns false for PENDING status`() {
        val req = DeferralRequest(status = "PENDING")
        assertFalse(req.isReviewed())
    }

    @Test
    fun `displayStatus capitalizes first letter`() {
        val req = DeferralRequest(status = "APPROVED")
        assertEquals("Approved", req.displayStatus())
    }

    @Test
    fun `displayStatus handles PENDING`() {
        val req = DeferralRequest(status = "PENDING")
        assertEquals("Pending", req.displayStatus())
    }

    @Test
    fun `default status is PENDING`() {
        val req = DeferralRequest()
        assertEquals("PENDING", req.status)
    }

    @Test
    fun `copy preserves all fields`() {
        val original = DeferralRequest(
            id = "req-1", studentId = "s1", courseCode = "CMPT 395",
            status = "PENDING", facultyId = "f1", originalInstructorId = "i1"
        )
        val copy = original.copy(status = "APPROVED")
        assertEquals("APPROVED", copy.status)
        assertEquals("req-1", copy.id)
        assertEquals("s1", copy.studentId)
        assertEquals("f1", copy.facultyId)
        assertEquals("i1", copy.originalInstructorId)
    }
}

class DeferralSlotTest {

    @Test
    fun `isFull returns false when under capacity`() {
        val slot = DeferralSlot(capacity = 40, approvedRequestIds = listOf("r1", "r2"))
        assertFalse(slot.isFull())
    }

    @Test
    fun `isFull returns true when at capacity`() {
        val ids = (1..40).map { "req-$it" }
        val slot = DeferralSlot(capacity = 40, approvedRequestIds = ids)
        assertTrue(slot.isFull())
    }

    @Test
    fun `isFull returns true when over capacity`() {
        val ids = (1..45).map { "req-$it" }
        val slot = DeferralSlot(capacity = 40, approvedRequestIds = ids)
        assertTrue(slot.isFull())
    }

    @Test
    fun `currentEnrolled returns correct count`() {
        val slot = DeferralSlot(approvedRequestIds = listOf("r1", "r2", "r3"))
        assertEquals(3, slot.currentEnrolled())
    }

    @Test
    fun `currentEnrolled returns 0 for empty slot`() {
        val slot = DeferralSlot()
        assertEquals(0, slot.currentEnrolled())
    }

    @Test
    fun `default capacity is 40`() {
        val slot = DeferralSlot()
        assertEquals(40, slot.capacity)
    }

    @Test
    fun `slot preserves all fields`() {
        val slot = DeferralSlot(
            id = "slot-1", date = "04/15/2026", slotType = 1,
            startTime = "9:00 AM", endTime = "12:00 PM",
            roomID = "5-323", capacity = 30, proctorId = "proctor-1"
        )
        assertEquals("slot-1", slot.id)
        assertEquals("04/15/2026", slot.date)
        assertEquals(1, slot.slotType)
        assertEquals("9:00 AM", slot.startTime)
        assertEquals("12:00 PM", slot.endTime)
        assertEquals("5-323", slot.roomID)
        assertEquals(30, slot.capacity)
        assertEquals("proctor-1", slot.proctorId)
    }
}

class ExamTest {

    @Test
    fun `getName returns exam name`() {
        val exam = Exam(name = "CMPT 395 - Software Engineering")
        assertEquals("CMPT 395 - Software Engineering", exam.getName())
    }

    @Test
    fun `getName returns empty string when null`() {
        val exam = Exam()
        assertEquals("", exam.getName())
    }

    @Test
    fun `getExamID returns correct ID`() {
        val exam = Exam(examID = "CMPT395_FINAL")
        assertEquals("CMPT395_FINAL", exam.getExamID())
    }

    @Test
    fun `getDate returns formatted date`() {
        val exam = Exam(date = "04/15/2026")
        assertEquals("04/15/2026", exam.getDate())
    }

    @Test
    fun `getDate returns default when null`() {
        val exam = Exam()
        assertEquals("00/00/0000", exam.getDate())
    }

    @Test
    fun `getRoomID returns room identifier`() {
        val exam = Exam(roomID = "5-323")
        assertEquals("5-323", exam.getRoomID())
    }

    @Test
    fun `getSlotInt returns slot number`() {
        val exam = Exam(slot = 2)
        assertEquals(2, exam.getSlotInt())
    }

    @Test
    fun `getSlotInt returns 0 when null`() {
        val exam = Exam()
        assertEquals(0, exam.getSlotInt())
    }

    @Test
    fun `getInstructorId returns instructor UUID`() {
        val exam = Exam(instructorId = "uuid-123")
        assertEquals("uuid-123", exam.getInstructorId())
    }

    @Test
    fun `getInstructorId returns empty when null`() {
        val exam = Exam()
        assertEquals("", exam.getInstructorId())
    }

    @Test
    fun `getDurationMinutes defaults to 180`() {
        val exam = Exam()
        assertEquals(180, exam.getDurationMinutes())
    }

    @Test
    fun `getDurationMinutes returns custom value`() {
        val exam = Exam(durationMinutes = 120)
        assertEquals(120, exam.getDurationMinutes())
    }

    @Test
    fun `getProctors returns empty list when null`() {
        val exam = Exam()
        assertTrue(exam.getProctors().isEmpty())
    }

    @Test
    fun `addProctor adds to proctor list`() {
        val exam = Exam()
        exam.addProctor("proctor-1")
        exam.addProctor("proctor-2")
        assertEquals(2, exam.getProctors().size)
        assertTrue(exam.getProctors().contains("proctor-1"))
    }
}

class UserTest {

    @Test
    fun `getName returns full name when both set`() {
        val user = User(first = "Vincent", last = "Hoang")
        assertEquals("Vincent Hoang", user.getName())
    }

    @Test
    fun `getName returns first only when last is null`() {
        val user = User(first = "Vincent")
        assertEquals("Vincent", user.getName())
    }

    @Test
    fun `getName returns last only when first is null`() {
        val user = User(last = "Hoang")
        assertEquals("Hoang", user.getName())
    }

    @Test
    fun `getName returns empty when both null`() {
        val user = User()
        assertEquals("", user.getName())
    }

    @Test
    fun `getExams returns empty list when null`() {
        val user = User()
        assertTrue(user.getExams().isEmpty())
    }

    @Test
    fun `addExam adds to exam list`() {
        val user = User()
        val exam = Exam(name = "CMPT 395")
        user.addExam(exam)
        assertEquals(1, user.getExams().size)
        assertEquals("CMPT 395", user.getExams()[0].getName())
    }

    @Test
    fun `getDeferralList returns empty when null`() {
        val user = User()
        assertTrue(user.getDeferralList().isEmpty())
    }

    @Test
    fun `addDeferral adds to deferral list`() {
        val user = User()
        user.addDeferral("req-001")
        user.addDeferral("req-002")
        assertEquals(2, user.getDeferralList().size)
    }
}