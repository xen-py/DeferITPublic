package com.gforce.deferit.objects

import com.gforce.deferit.database.DeferralRequest
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Singleton responsible for the business logic of evaluating exam deferral requests.
 *
 * It implements automated rules to reduce manual workload for faculty and proctors,
 * while ensuring sensitive or complex cases are flagged for human review.
 */
object RequestManager {

    /**
     * Data class to hold the result of an automated request evaluation.
     * @property status The suggested status for the request (e.g., "APPROVED", "PENDING", "REJECTED").
     * @property message A descriptive message explaining the reason for the suggested status.
     */
    data class EvaluationResult(
        val status: String,
        val message: String
    )

    /**
     * Evaluates a deferral request based on university business rules and current capacity.
     *
     * The evaluation follows these steps:
     * 1. **Capacity Check**: Rejects the request if the target room is full.
     * 2. **Repeat Deferral Check**: Flags the request for manual review if this exam has been deferred before.
     * 3. **Proximity Check**: Flags the request for manual review if submitted less than 7 days before the exam.
     * 4. **Reason Routing**:
     *    - "Religious": Automatically approved based on university policy.
     *    - "Medical", "Bereavement", "Emergency": Requires manual verification of documentation/circumstances.
     *
     * @param request The [DeferralRequest] data submitted by the student.
     * @param currentRoomCapacity The number of seats currently available in the requested deferral room.
     * @param hasPreviousDeferrals Boolean indicating if the student has already deferred this specific exam once.
     * @return An [EvaluationResult] containing the suggested status and an explanation for the student.
     */
    fun evaluateRequest(
        request: DeferralRequest,
        currentRoomCapacity: Int,
        hasPreviousDeferrals: Boolean
    ): EvaluationResult {

        // 1. Capacity Check: Auto-Deny if no room is available.
        if (currentRoomCapacity <= 0) {
            return EvaluationResult("REJECTED", "Rejected: Requested room is currently at full capacity.")
        }

        // 2. Repeat Deferral Check: Hard limit or manual review.
        // Universities typically flag second deferrals for high-level manual review.
        if (hasPreviousDeferrals) {
            return EvaluationResult("PENDING", "Pending: This exam has already been deferred once. Manual proctor review required for second deferral.")
        }

        // 3. Proximity to Exam Check: Urgent requests need manual handling.
        // If submitted less than 7 days before the exam, it requires proctor eyes.
        if (isCloseToExamDate(request.examDate, 7)) {
            return EvaluationResult("PENDING", "Pending: Request submitted less than 7 days before the exam date. Urgent manual review required.")
        }

        // 4. Category-Based Intelligent Routing
        return when (request.reasonCategory) {
            "Religious" -> {
                // Auto-Approve: Standard university accommodation policy.
                EvaluationResult("APPROVED", "Automatically approved based on Religious Observance policy. Session proctor notified.")
            }
            
            "Medical" -> {
                // Auto-Pend: Proctor MUST manually verify the uploaded doctor's note.
                EvaluationResult("PENDING", "Pending: Medical documentation must be verified by a proctor before approval.")
            }
            
            "Bereavement", "Emergency" -> {
                // Auto-Pend: Requires human verification and empathy check.
                EvaluationResult("PENDING", "Pending: Sensitivity check required. A proctor will review your details shortly.")
            }
            
            else -> {
                // Catch-all: Default to manual review for safety.
                EvaluationResult("PENDING", "Pending: Request submitted for proctor review.")
            }
        }
    }

    /**
     * Determines if an exam date is within a specific threshold of days from the current date.
     *
     * @param dateString The date of the exam in "MM/dd/yyyy" format.
     * @param daysThreshold The number of days considered "close" to the exam date.
     * @return `true` if the date is within the threshold or if the date format is unreadable.
     */
    private fun isCloseToExamDate(dateString: String, daysThreshold: Int): Boolean {
        if (dateString.isEmpty()) return true
        
        return try {
            val sdf = SimpleDateFormat("MM/dd/yyyy", Locale.US)
            sdf.isLenient = false
            val examDate = sdf.parse(dateString) ?: return true
            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.time

            val diffInMillies = examDate.time - today.time
            val diffInDays = TimeUnit.DAYS.convert(diffInMillies, TimeUnit.MILLISECONDS)

            // If exam is today or in the past, or within the threshold
            diffInDays < daysThreshold
        } catch (e: Exception) {
            // Flag for review if the date format is unreadable
            true
        }
    }

}
