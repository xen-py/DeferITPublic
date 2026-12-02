package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.objects.DeferralSlot

// ── Colors ────────────────────────────────────────────────────────────────────

private val FormBg             = Color(0xFF121212)
private val FormCard           = Color(0xB3272727)
private val FormAccent         = Color(0xFF1FA1F4)
private val FormTextPrimary    = Color(0xFFFFFFFF)
private val FormTextSecondary  = Color(0xFF888888)
private val FormProgressBg     = Color(0xFF2A2A2A)
private val FormAvailable      = Color(0xFF4CAF50)
private val FormFull           = Color(0xFFE53935)


// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * A multi-step form screen where students select a specific exam and a target deferral date.
 *
 * This screen handles:
 * - Loading available [DeferralSlot]s from the database.
 * - Validating that the student doesn't select the original exam date/time for deferral.
 * - Visual indicators for slot capacity (Full vs. Available).
 * - Navigation between the exam selection and the reason/documentation step.
 *
 * @param vm The shared [DeferralViewModel] managing the deferral request state.
 * @param studentId The unique ID of the student.
 * @param proctorId Optional ID of a specific proctor (if pre-selected).
 * @param courseCode The code of the course (e.g., "CMPT 395").
 * @param exams List of available exam types (Midterm, Final, etc.).
 * @param currentStep Progress indicator (current).
 * @param totalSteps Progress indicator (total).
 * @param onNext Callback for proceeding to the next step.
 * @param onBack Callback for returning to the previous screen.
 * @param onFinish Callback for completing the entire flow.
 */
@Suppress("SpellCheckingInspection")
@Composable
internal fun ExamFormScreen(
    vm: DeferralViewModel = viewModel(),
    studentId: String = "",
    proctorId: String = "",
    courseCode: String = "CMPT 395",
    exams: List<String> = listOf("Midterm 1", "Midterm 2", "Final"),
    currentStep: Int = 2,
    totalSteps: Int = 4,
    onNext: () -> Unit = {},
    onBack: () -> Unit = {},
    onFinish: () -> Unit = {}
) {
    val s = rememberScale()
    var selectedTab    by remember { mutableIntStateOf(1) }
    var selectedExam   by remember { mutableStateOf(exams.lastOrNull() ?: "") }
    var selectedSlot   by remember { mutableStateOf<DeferralSlot?>(null) }
    var showWhyScreen  by remember { mutableStateOf(false) }

    val availableSlots by vm.availableSlots.collectAsState()
    val availableExams by vm.availableExams.collectAsState()
    val studentRequests by vm.studentRequests.collectAsState()

    LaunchedEffect(studentId) {
        vm.loadDeferralSlots()
        if (selectedExam.isNotEmpty()) {
            vm.setExamByName(selectedExam)
        }
        if (studentId.isNotEmpty()) {
            vm.loadExams(studentId = studentId)
            vm.loadStudentRequests(studentId)
        }
    }

    // Switch to the second part of the form (TellUsWhyScreen) if triggered
    if (showWhyScreen) {
        TellUsWhyScreen(
            vm = vm,
            studentId = studentId,
            courseCode = courseCode,
            proctorId = proctorId,
            onBack = { showWhyScreen = false },
            onNext = onFinish
        )
        return
    }

    Scaffold(
        containerColor = FormBg,
        bottomBar = {
            // Navigation bar is visual only during the form flow
            Box(modifier = Modifier.alpha(0.5f)) {
                BottomNavigationBar(
                    selectedTab = selectedTab,
                    onTabSelected = { /* Disabled in flow */ }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = s.dp(20))
                    .padding(bottom = s.dp(100))
            ) {
                Spacer(modifier = Modifier.height(s.dp(48)))

                // Header with back arrow
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(32))
                            .clickable { onBack() }
                            .drawBehind { drawFormBackArrow() }
                    )
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Text(
                        text = courseCode,
                        color = FormTextPrimary,
                        fontSize = s.sp(22),
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // Visual Step Progress Indicator
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$currentStep of $totalSteps Steps",
                        color = FormTextSecondary,
                        fontSize = s.sp(13)
                    )
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.dp(3))
                            .clip(RoundedCornerShape(2.dp))
                            .background(FormProgressBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(currentStep.toFloat() / totalSteps.toFloat())
                                .height(s.dp(3))
                                .clip(RoundedCornerShape(2.dp))
                                .background(FormAccent)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(28)))

                // Exam Type Selection
                Text(
                    text = "Select The Exam:",
                    color = FormTextPrimary,
                    fontSize = s.sp(17),
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(s.dp(14)))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.dp(12))
                ) {
                    exams.forEach { exam ->
                        val isSelected = exam == selectedExam
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(s.dp(80))
                                .clip(RoundedCornerShape(s.dp(12)))
                                .background(FormCard)
                                .then(
                                    if (isSelected) Modifier.border(
                                        width = 2.dp,
                                        color = FormAccent,
                                        shape = RoundedCornerShape(s.dp(12))
                                    ) else Modifier
                                )
                                .clickable {
                                    selectedExam = exam
                                    vm.setExamByName(exam)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = exam,
                                color = if (isSelected) FormTextPrimary else FormTextSecondary,
                                fontSize = s.sp(13),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(28)))

                // Date/Slot Selection
                Text(
                    text = "Select The Available Dates:",
                    color = FormTextPrimary,
                    fontSize = s.sp(17),
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(s.dp(14)))

                if (availableSlots.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(s.dp(100)), contentAlignment = Alignment.Center) {
                        Text("No deferral slots available. Contact Admin.", color = Color.Gray)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(s.dp(12))) {
                        val originalExam = vm.selectedExam.collectAsState().value
                        availableSlots.forEach { slot ->
                            val isSelected = slot == selectedSlot
                            val isFull = slot.isFull()
                            
                            // VALIDATION: Check for conflicts with existing schedule
                            val isSameAsOriginal = originalExam != null &&
                                    slot.date == originalExam.getDate() &&
                                    slot.slotType == originalExam.getSlotInt()

                            val hasScheduleConflict = availableExams.any { ex ->
                                // Only check conflict with OTHER exams, not the one being deferred
                                ex.getExamID() != originalExam?.getExamID() &&
                                ex.getDate() == slot.date && ex.getSlotInt() == slot.slotType
                            }

                            val hasRequestConflict = studentRequests.any { req ->
                                (req.status == "APPROVED" || req.status == "PENDING") &&
                                        req.examDate == slot.date && req.examSlot == slot.slotType
                            }
                            
                            val isDisabled = isFull || isSameAsOriginal || hasScheduleConflict || hasRequestConflict
                            
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(s.dp(12)))
                                    .background(if (isDisabled) FormCard.copy(alpha = 0.4f) else FormCard)
                                    .then(
                                        if (isSelected) Modifier.border(
                                            width = 2.dp,
                                            color = FormAccent,
                                            shape = RoundedCornerShape(s.dp(12))
                                        ) else Modifier
                                    )
                                    .clickable(enabled = !isDisabled) {
                                        selectedSlot = slot
                                        vm.setDeferralSlot(slot)
                                    }
                                    .padding(horizontal = s.dp(16), vertical = s.dp(14))
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = slot.date,
                                            color = if (isDisabled) FormTextPrimary.copy(alpha = 0.4f) else FormTextPrimary,
                                            fontSize = s.sp(15),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = when {
                                                isSameAsOriginal -> "Original Time"
                                                hasScheduleConflict -> "Schedule Conflict"
                                                hasRequestConflict -> "Conflict"
                                                isFull -> "Full"
                                                else -> "Available"
                                            },
                                            color = when {
                                                isSameAsOriginal -> Color(0xFFFFC107)
                                                hasScheduleConflict || hasRequestConflict -> Color(0xFFF44336)
                                                isFull -> FormFull
                                                else -> FormAvailable
                                            },
                                            fontSize = s.sp(13),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(s.dp(6)))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${slot.startTime} - ${slot.endTime}",
                                            color = if (isDisabled) FormTextSecondary.copy(alpha = 0.4f) else FormTextSecondary,
                                            fontSize = s.sp(13)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(s.dp(20))
                                                .alpha(if (isDisabled) 0.4f else 1f)
                                                .drawBehind { drawMonitorIcon() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(32)))
            }

            // Pinned "Next" Button
            val isNextEnabled = selectedSlot != null
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = s.dp(20))
                    .padding(bottom = s.dp(24))
                    .height(s.dp(54))
                    .clip(RoundedCornerShape(s.dp(14)))
                    .background(if (isNextEnabled) FormAccent else FormAccent.copy(alpha = 0.5f))
                    .clickable(enabled = isNextEnabled) { showWhyScreen = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Next",
                    color = FormTextPrimary.copy(alpha = if (isNextEnabled) 1f else 0.5f),
                    fontSize = s.sp(16),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ── Canvas Helpers ────────────────────────────────────────────────────────────

/** Draws a custom back arrow on a Canvas. */
private fun DrawScope.drawFormBackArrow() {
    val color = Color(0xFFFFFFFF)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = 6.dp.toPx()
    val sw = 2.2.dp.toPx()
    drawLine(color, Offset(cx + s * 0.4f, cy - s * 0.6f), Offset(cx - s * 0.4f, cy), sw)
    drawLine(color, Offset(cx - s * 0.4f, cy), Offset(cx + s * 0.4f, cy + s * 0.6f), sw)
}

/** Draws a stylized monitor icon on a Canvas. */
private fun DrawScope.drawMonitorIcon() {
    val c = Color(0xFF888888)
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val w = size.width * 0.8f
    val h = size.height * 0.6f
    drawRoundRect(c, Offset(cx - w / 2f, cy - h / 2f - 1.dp.toPx()), Size(w, h), CornerRadius(2.dp.toPx()), style = Stroke(sw))
    drawLine(c, Offset(cx, cy + h / 2f - 1.dp.toPx()), Offset(cx, cy + h / 2f + 3.dp.toPx()), sw)
    drawLine(c, Offset(cx - 4.dp.toPx(), cy + h / 2f + 3.dp.toPx()), Offset(cx + 4.dp.toPx(), cy + h / 2f + 3.dp.toPx()), sw)
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, showSystemUi = true)
@Composable
fun ExamFormScreenPreview() {
    val s = rememberScale()
    ExamFormScreen()
}
