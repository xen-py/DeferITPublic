package com.gforce.deferit.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.viewmodel.SubmissionStatus
import com.gforce.deferit.objects.DeferralSlot

/**
 * Screen used by students to submit a formal exam deferral request.
 *
 * This screen allows the student to:
 * 1. Select an enrolled course/exam from a dropdown.
 * 2. Select an available deferral date and time slot.
 * 3. Choose a reason category (Medical, Religious, etc.).
 * 4. Provide additional text details for the request.
 * 5. Submit the request after passing a collision check (ensuring no overlapping deferrals).
 *
 * It uses the [DeferralViewModel] to manage the state of available exams, slots, and the
 * submission process.
 *
 * @param studentId The unique identifier of the student making the request.
 * @param onBack Callback to return to the previous screen.
 * @param onSubmitSuccess Callback triggered after a successful request submission.
 * @param deferralViewModel Shared ViewModel for managing deferral data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeferralRequestScreen(
    modifier: Modifier = Modifier,
    studentId: String = "",
    onBack: () -> Unit = {},
    onSubmitSuccess: () -> Unit = {},
    deferralViewModel: DeferralViewModel = viewModel()
) {
    val s = rememberScale()
    var selectedCourse by remember { mutableStateOf("") }
    var courseDropdownExpanded by remember { mutableStateOf(false) }
    var selectedSlot by remember { mutableStateOf<DeferralSlot?>(null) }
    var dateDropdownExpanded by remember { mutableStateOf(false) }
    var selectedReason by remember { mutableStateOf("") }
    var reasonDropdownExpanded by remember { mutableStateOf(false) }
    var additionalDetails by remember { mutableStateOf("") }
    var showConfirmation by remember { mutableStateOf(false) }
    var collisionError by remember { mutableStateOf<String?>(null) }

    val submissionStatus by deferralViewModel.submissionStatus.collectAsState()
    val availableExams by deferralViewModel.availableExams.collectAsState()
    val availableSlots by deferralViewModel.availableSlots.collectAsState()
    val studentRequests by deferralViewModel.studentRequests.collectAsState()

    // Filter unique course names from available exams
    val enrolledCourses = remember(availableExams) {
        availableExams.map { it.getName() }.distinct()
    }
    val reasons = listOf("Medical", "Religious", "Bereavement", "Emergency", "Other")

    // Fetch necessary data when student ID is available
    LaunchedEffect(studentId) {
        if (studentId.isNotEmpty()) {
            deferralViewModel.loadExams(studentId = studentId)
            deferralViewModel.loadStudentRequests(studentId)
            deferralViewModel.loadDeferralSlots()
        }
    }

    // Confirmation dialog before submission
    if (showConfirmation) {
        DeferralConfirmationDialog(
            course = selectedCourse,
            date = selectedSlot?.date ?: "",
            reason = selectedReason,
            onConfirm = {
                showConfirmation = false
                deferralViewModel.submitRequest(studentId)
            },
            onDismiss = { showConfirmation = false }
        )
    }

    Scaffold(
        bottomBar = {
            // Lock and grey out nav bar during the request flow to maintain focus
            Box(modifier = Modifier.alpha(0.5f)) {
                DeferralBottomNavBar()
            }
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = s.dp(24))
            ) {
                Spacer(modifier = Modifier.height(s.dp(16)))

                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Text(text = "Request a Deferral", color = Color.White, fontSize = s.sp(22), fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(s.dp(28)))

                // Course Selection
                Text(text = "Course", color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = s.dp(4)))
                Spacer(modifier = Modifier.height(s.dp(8)))

                ExposedDropdownMenuBox(
                    expanded = courseDropdownExpanded,
                    onExpandedChange = { courseDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCourse,
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text("Select a course") },
                        trailingIcon = { Icon(imageVector = Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color.White) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        shape = RoundedCornerShape(s.dp(16)),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color(0xFF2A2A2A),
                            focusedBorderColor = Color(0xFF1FA1F4),
                            unfocusedContainerColor = Color(0xFF1E1E1E),
                            focusedContainerColor = Color(0xFF1E1E1E),
                            unfocusedTextColor = Color.White,
                            focusedTextColor = Color.White
                        ),
                        singleLine = true
                    )
                    ExposedDropdownMenu(
                        expanded = courseDropdownExpanded,
                        onDismissRequest = { courseDropdownExpanded = false },
                        containerColor = Color(0xFF1E1E1E)
                    ) {
                        enrolledCourses.forEach { course ->
                            DropdownMenuItem(
                                text = { Text(course, color = Color.White) },
                                onClick = {
                                    selectedCourse = course
                                    val exam = availableExams.find { it.getName() == course }
                                    if (exam != null) deferralViewModel.setExam(exam)
                                    courseDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(20)))

                // Deferral Slot Selection
                Text(text = "Available Deferral Dates", color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = s.dp(4)))
                Spacer(modifier = Modifier.height(s.dp(8)))

                ExposedDropdownMenuBox(
                    expanded = dateDropdownExpanded,
                    onExpandedChange = { dateDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedSlot?.let { "${it.date} (${it.startTime})" } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text("Select a date and time") },
                        trailingIcon = { Icon(imageVector = Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color.White) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        shape = RoundedCornerShape(s.dp(16)),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color(0xFF2A2A2A),
                            focusedBorderColor = Color(0xFF1FA1F4),
                            unfocusedContainerColor = Color(0xFF1E1E1E),
                            focusedContainerColor = Color(0xFF1E1E1E),
                            unfocusedTextColor = Color.White,
                            focusedTextColor = Color.White
                        ),
                        singleLine = true
                    )
                    ExposedDropdownMenu(
                        expanded = dateDropdownExpanded,
                        onDismissRequest = { dateDropdownExpanded = false },
                        containerColor = Color(0xFF1E1E1E)
                    ) {
                        availableSlots.forEach { slot ->
                            val isFull = slot.isFull()
                            DropdownMenuItem(
                                text = { 
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${slot.date} - ${slot.startTime}", color = if (isFull) Color.Gray else Color.White)
                                        if (isFull) Text("FULL", color = Color.Red, fontSize = s.sp(10))
                                    }
                                },
                                onClick = {
                                    if (!isFull) {
                                        selectedSlot = slot
                                        deferralViewModel.setDeferralSlot(slot)
                                        collisionError = null
                                        dateDropdownExpanded = false
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(20)))

                // Reason Selection
                Text(text = "Reason for Deferral", color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = s.dp(4)))
                Spacer(modifier = Modifier.height(s.dp(8)))

                ExposedDropdownMenuBox(
                    expanded = reasonDropdownExpanded,
                    onExpandedChange = { reasonDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedReason,
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text("Select a reason") },
                        trailingIcon = { Icon(imageVector = Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color.White) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        shape = RoundedCornerShape(s.dp(16)),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color(0xFF2A2A2A),
                            focusedBorderColor = Color(0xFF1FA1F4),
                            unfocusedContainerColor = Color(0xFF1E1E1E),
                            focusedContainerColor = Color(0xFF1E1E1E),
                            unfocusedTextColor = Color.White,
                            focusedTextColor = Color.White
                        ),
                        singleLine = true
                    )
                    ExposedDropdownMenu(
                        expanded = reasonDropdownExpanded,
                        onDismissRequest = { reasonDropdownExpanded = false },
                        containerColor = Color(0xFF1E1E1E)
                    ) {
                        reasons.forEach { reason ->
                            DropdownMenuItem(
                                text = { Text(reason, color = Color.White) },
                                onClick = {
                                    selectedReason = reason
                                    deferralViewModel.setReason(reason, additionalDetails)
                                    reasonDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(20)))

                // Additional Details
                Text(text = "Additional Details", color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = s.dp(4)))
                Spacer(modifier = Modifier.height(s.dp(8)))

                OutlinedTextField(
                    value = additionalDetails,
                    onValueChange = { 
                        additionalDetails = it 
                        deferralViewModel.setReason(selectedReason, it)
                    },
                    placeholder = { Text("Provide any additional information...") },
                    modifier = Modifier.fillMaxWidth().height(s.dp(120)),
                    shape = RoundedCornerShape(s.dp(16)),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFF2A2A2A),
                        focusedBorderColor = Color(0xFF1FA1F4),
                        unfocusedContainerColor = Color(0xFF1E1E1E),
                        focusedContainerColor = Color(0xFF1E1E1E),
                        unfocusedTextColor = Color.White,
                        focusedTextColor = Color.White
                    ),
                    maxLines = 5
                )

                // Error feedback for overlapping deferrals
                if (collisionError != null) {
                    Text(text = collisionError!!, color = Color.Red, fontSize = s.sp(12), modifier = Modifier.padding(top = s.dp(8), start = s.dp(4)))
                }

                Spacer(modifier = Modifier.height(s.dp(32)))

                // Validation and Submission Trigger
                Button(
                    onClick = {
                        // CHECK FOR COLLISIONS: Ensure the student doesn't have another request at the same time
                        val hasCollision = studentRequests.any {
                            (it.status == "PENDING" || it.status == "APPROVED") && 
                            it.examDate == selectedSlot?.date && it.examSlot == selectedSlot?.slotType
                        }
                        if (hasCollision) {
                            collisionError = "Collision: You already have a deferral scheduled for this time slot."
                        } else {
                            showConfirmation = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(s.dp(52)),
                    shape = RoundedCornerShape(s.dp(60)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1FA1F4),
                        disabledContainerColor = Color(0xFF1FA1F4).copy(alpha = 0.4f)
                    ),
                    enabled = selectedCourse.isNotEmpty() && selectedSlot != null && selectedReason.isNotEmpty() && submissionStatus !is SubmissionStatus.Loading
                ) {
                    if (submissionStatus is SubmissionStatus.Loading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                    } else {
                        Text(text = "Submit Request", fontSize = s.sp(20), fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(20)))
            }

            // Status feedback overlay (Success/Error)
            if (submissionStatus is SubmissionStatus.Success || submissionStatus is SubmissionStatus.Error) {
                StatusOverlay(
                    status = submissionStatus,
                    onDismiss = { 
                        if (submissionStatus is SubmissionStatus.Success) onSubmitSuccess()
                        deferralViewModel.resetStatus()
                    }
                )
            }
        }
    }
}

/**
 * Confirmation dialog shown before final submission of a deferral request.
 */
@Composable
fun DeferralConfirmationDialog(
    course: String,
    date: String,
    reason: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = rememberScale()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E1E),
        title = { Text(text = "Confirm Deferral Request", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(s.dp(8))) {
                Text("Confirm details for $course:", color = Color.Gray, fontSize = s.sp(13))
                ConfirmationRow("Date", date)
                ConfirmationRow("Reason", reason)
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA1F4))) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Color.Gray) }
        }
    )
}

/**
 * Key-value pair row for the confirmation dialog.
 */
@Composable
fun ConfirmationRow(label: String, value: String) {
    val s = rememberScale()
    Row {
        Text(text = "$label: ", color = Color.Gray, fontSize = s.sp(13))
        Text(text = value, color = Color.White, fontSize = s.sp(13), fontWeight = FontWeight.Bold)
    }
}

/** Placeholder for consistent navigation bar rendering in the deferral flow. */
@Composable
fun DeferralBottomNavBar() {
    val s = rememberScale()
    // Nav bar component kept consistent
}

@Preview(showBackground = true)
@Composable
fun DeferralRequestScreenPreview() {
    val s = rememberScale()
    DeferralRequestScreen()
}