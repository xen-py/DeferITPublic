// ActiveSessionScreen.kt
package com.gforce.deferit.screens

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.delay

/**
 * Data model representing a student's status within an active proctoring session.
 * 
 * @property name The student's full display name.
 * @property studentId A truncated or display version of the student's ID.
 * @property course The course code for which the exam is being taken.
 * @property totalMinutes The total duration allowed for the exam.
 * @property instructions Specific proctoring instructions provided by the instructor.
 * @property isPresent Boolean indicating if the student has been checked in by the proctor.
 * @property remainingSeconds The real-time countdown of seconds remaining for this student.
 */
data class StudentExamEntry(
    val name: String,
    val studentId: String,
    val course: String,
    val totalMinutes: Int,
    val instructions: String,
    val isPresent: Boolean = false,
    val remainingSeconds: Int = totalMinutes * 60
)

/**
 * Data model representing exam materials uploaded by faculty for a course.
 */
data class ExamMaterial(
    val courseCode: String,
    val fileName: String,
    val fileUrl: String,
    val copiesNeeded: Int,
    val instructions: String
)

/**
 * Screen used by Proctors to manage and monitor a live examination session.
 * 
 * This screen provides tools for:
 * - **Attendance**: Checking in approved students as they arrive.
 * - **Timer Management**: Starting a synchronized countdown for all present students.
 * - **Monitoring**: Real-time tracking of remaining time for each student with color-coded alerts.
 * - **Reporting**: Submitting incident reports directly to Firebase.
 * - **Communication**: Quick access to contact the course faculty.
 * 
 * It features an automated timer loop that updates every second and triggers
 * system alerts when a student's time expires.
 * 
 * @param slotId The ID of the [DeferralSlot] being proctored.
 * @param onBack Callback to return to the previous schedule view.
 * @param onContactFaculty Callback to open the messaging system.
 * @param onEndSession Callback triggered when the proctor manually finalizes the session.
 */
@Composable
fun ActiveSessionScreen(
    modifier: Modifier = Modifier,
    slotId: String = "",
    onBack: () -> Unit = {},
    onContactFaculty: () -> Unit = {},
    onEndSession: () -> Unit = {}
) {
    val s = rememberScale()
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current

    var room by remember { mutableStateOf("") }
    var sessionDate by remember { mutableStateOf("") }
    var slotType by remember { mutableIntStateOf(0) }
    var sessionStarted by remember { mutableStateOf(false) }
    var sessionEnded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(!isInspection) }

    var students by remember {
        mutableStateOf(
            if (isInspection) listOf(
                StudentExamEntry("Sarah Johnson", "S001", "CMPT 395", 120, "No calculators. Open book."),
                StudentExamEntry("Alex Turner", "S002", "PHYS 126", 90, "Closed book. Calculator permitted.")
            ) else emptyList()
        )
    }

    var examMaterials by remember { mutableStateOf<List<ExamMaterial>>(emptyList()) }
    var showMaterials by remember { mutableStateOf(false) }

    // Load session and student data from Firebase
    LaunchedEffect(slotId) {
        if (isInspection || slotId.isEmpty()) {
            isLoading = false
            return@LaunchedEffect
        }
        Firebase.database.reference.child("deferral_slots").child(slotId)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    room = snapshot.child("roomID").getValue(String::class.java) ?: ""
                    sessionDate = snapshot.child("date").getValue(String::class.java) ?: ""
                    slotType = snapshot.child("slotType").getValue(Int::class.java) ?: 0

                    // Fetch all approved requests matching this slot's date
                    Firebase.database.reference.child("deferral_requests")
                        .addListenerForSingleValueEvent(object : ValueEventListener {
                            override fun onDataChange(reqSnapshot: DataSnapshot) {
                                val slotDate = snapshot.child("date").getValue(String::class.java) ?: ""
                                val loadedStudents = mutableListOf<StudentExamEntry>()

                                // Cross-reference with user node for full names
                                Firebase.database.reference.child("users")
                                    .addListenerForSingleValueEvent(object : ValueEventListener {
                                        override fun onDataChange(usersSnapshot: DataSnapshot) {
                                            val nameMap = mutableMapOf<String, String>()
                                            for (userChild in usersSnapshot.children) {
                                                val dbKey = userChild.key ?: ""
                                                val first = userChild.child("first").getValue(String::class.java) ?: ""
                                                val last = userChild.child("last").getValue(String::class.java) ?: ""
                                                val username = userChild.child("username").getValue(String::class.java) ?: ""
                                                nameMap[dbKey] = if (first.isNotBlank() || last.isNotBlank()) "$first $last".trim() else username
                                            }

                                            for (reqChild in reqSnapshot.children) {
                                                val reqDate = reqChild.child("examDate").getValue(String::class.java) ?: ""
                                                val reqStatus = reqChild.child("status").getValue(String::class.java) ?: ""

                                                if (reqDate == slotDate && reqStatus.equals("APPROVED", ignoreCase = true)) {
                                                    val studentDbId = reqChild.child("studentId").getValue(String::class.java) ?: ""
                                                    val courseCode = reqChild.child("courseCode").getValue(String::class.java) ?: ""
                                                    val studentName = nameMap[studentDbId] ?: studentDbId.take(10)

                                                    val minutes = when (slotType) {
                                                        1 -> 180  // 3hr blocks based on university policy
                                                        2 -> 180
                                                        3 -> 180
                                                        else -> 120
                                                    }

                                                    loadedStudents.add(
                                                        StudentExamEntry(
                                                            name = studentName,
                                                            studentId = studentDbId.takeLast(6),
                                                            course = courseCode,
                                                            totalMinutes = minutes,
                                                            instructions = ""
                                                        )
                                                    )
                                                }
                                            }

                                            students = loadedStudents
                                            
                                            // Now fetch Exam Materials from exam_uploads
                                            Firebase.database.reference.child("exam_uploads")
                                                .addListenerForSingleValueEvent(object : ValueEventListener {
                                                    override fun onDataChange(examUploadsSnap: DataSnapshot) {
                                                        val materials = mutableListOf<ExamMaterial>()
                                                        val courseCounts = students.groupingBy { it.course }.eachCount()

                                                        for (examSnap in examUploadsSnap.children) {
                                                            val courseCode = examSnap.child("courseCode").getValue(String::class.java) ?: ""
                                                            if (courseCounts.containsKey(courseCode)) {
                                                                materials.add(
                                                                    ExamMaterial(
                                                                        courseCode = courseCode,
                                                                        fileName = examSnap.child("fileName").getValue(String::class.java) ?: "Exam File",
                                                                        fileUrl = examSnap.child("fileUrl").getValue(String::class.java) ?: "",
                                                                        copiesNeeded = courseCounts[courseCode] ?: 0,
                                                                        instructions = examSnap.child("specialInstructions").getValue(String::class.java) ?: ""
                                                                    )
                                                                )
                                                            }
                                                        }
                                                        examMaterials = materials
                                                        
                                                        // Update student instructions if available from upload
                                                        students = students.map { s ->
                                                            val material = materials.find { it.courseCode == s.course }
                                                            if (material != null) s.copy(instructions = material.instructions) else s
                                                        }

                                                        isLoading = false
                                                    }
                                                    override fun onCancelled(error: DatabaseError) { isLoading = false }
                                                })
                                        }

                                        override fun onCancelled(error: DatabaseError) {
                                            isLoading = false
                                        }
                                    })
                            }

                            override fun onCancelled(error: DatabaseError) {
                                isLoading = false
                            }
                        })
                }

                override fun onCancelled(error: DatabaseError) {
                    isLoading = false
                }
            })
    }

    // Main countdown loop: updates student timers every second once session is live
    LaunchedEffect(sessionStarted, sessionEnded) {
        while (sessionStarted && !sessionEnded) {
            delay(1000L)
            students = students.map { student ->
                if (student.isPresent && student.remainingSeconds > 0) {
                    val newRemaining = student.remainingSeconds - 1
                    // Trigger alert sound when a student runs out of time
                    if (newRemaining == 0) {
                        try {
                            val alarm = MediaPlayer.create(context, Settings.System.DEFAULT_ALARM_ALERT_URI)
                            alarm?.setOnCompletionListener { it.release() }
                            alarm?.start()
                        } catch (e: Exception) {
                            try {
                                val notification = MediaPlayer.create(context, Settings.System.DEFAULT_NOTIFICATION_URI)
                                notification?.setOnCompletionListener { it.release() }
                                notification?.start()
                            } catch (_: Exception) {}
                        }
                    }
                    student.copy(remainingSeconds = newRemaining)
                } else {
                    student
                }
            }
        }
    }

    var showReportDialog by remember { mutableStateOf(false) }
    var reportText by remember { mutableStateOf("") }
    var reportSubmitted by remember { mutableStateOf(false) }
    var showEndDialog by remember { mutableStateOf(false) }

    val presentCount = students.count { it.isPresent }
    val finishedCount = students.count { it.isPresent && it.remainingSeconds <= 0 }
    val activeCount = students.count { it.isPresent && it.remainingSeconds > 0 }

    // Dialog for reporting proctoring incidents
    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Report an Issue", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Describe the issue or incident:", color = Color.Gray, fontSize = s.sp(13))
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    OutlinedTextField(
                        value = reportText,
                        onValueChange = { reportText = it },
                        placeholder = { Text("e.g. Student using phone, fire alarm, etc.") },
                        modifier = Modifier.fillMaxWidth().height(s.dp(100)),
                        shape = RoundedCornerShape(s.dp(12)),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color(0xFF2A2A2A),
                            focusedBorderColor = Color(0xFFF44336),
                            unfocusedContainerColor = Color(0xFF2A2A2A),
                            focusedContainerColor = Color(0xFF2A2A2A),
                            unfocusedPlaceholderColor = Color.Gray,
                            focusedPlaceholderColor = Color.Gray,
                            unfocusedTextColor = Color.White,
                            focusedTextColor = Color.White
                        ),
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reportText.isNotBlank()) {
                            val reportData = mapOf(
                                "slotId" to slotId,
                                "room" to room,
                                "date" to sessionDate,
                                "report" to reportText,
                                "timestamp" to com.google.firebase.database.ServerValue.TIMESTAMP
                            )
                            Firebase.database.reference.child("session_reports").push().setValue(reportData)
                        }
                        reportSubmitted = true
                        showReportDialog = false
                        reportText = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                    shape = RoundedCornerShape(s.dp(12))
                ) {
                    Text("Submit Report", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    // Confirmation dialog for ending the proctoring session
    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("End Session?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Are you sure you want to end this proctoring session?", color = Color.Gray, fontSize = s.sp(13))
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    Text("$presentCount/${students.size} students marked present", color = Color.White, fontSize = s.sp(13), fontWeight = FontWeight.Bold)
                    if (activeCount > 0) {
                        Spacer(modifier = Modifier.height(s.dp(4)))
                        Text("⚠️ $activeCount student(s) still have time remaining", color = Color(0xFFFFC107), fontSize = s.sp(12))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndDialog = false
                        sessionEnded = true
                        onEndSession()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                    shape = RoundedCornerShape(s.dp(12))
                ) {
                    Text("End Session", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    Scaffold(containerColor = Color(0xFF121212)) { innerPadding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1FA1F4))
            }
        } else {
            LazyColumn(
                modifier = modifier.fillMaxSize().padding(innerPadding)
            ) {
                // Header showing room and live status
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E1E1E))
                            .padding(horizontal = s.dp(8), vertical = s.dp(12)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(s.dp(4)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Active Session", color = Color.White, fontSize = s.sp(20), fontWeight = FontWeight.Bold)
                            Text(
                                text = if (room.isNotEmpty()) "Room $room • $sessionDate" else "Loading...",
                                color = Color.Gray, fontSize = s.sp(12)
                            )
                        }
                        if (sessionStarted && !sessionEnded) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(s.dp(8)))
                                    .background(Color(0xFFF44336).copy(alpha = 0.2f))
                                    .padding(horizontal = s.dp(10), vertical = s.dp(4))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(s.dp(8)).clip(CircleShape).background(Color(0xFFF44336)))
                                    Spacer(modifier = Modifier.width(s.dp(6)))
                                    Text(text = "LIVE", color = Color(0xFFF44336), fontSize = s.sp(10), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Summary Statistics
                item {
                    Spacer(modifier = Modifier.height(s.dp(12)))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)),
                        horizontalArrangement = Arrangement.spacedBy(s.dp(10))
                    ) {
                        SessionStatChip("Present", presentCount.toString(), Color(0xFF4CAF50), Modifier.weight(1f))
                        SessionStatChip("Active", activeCount.toString(), Color(0xFF1FA1F4), Modifier.weight(1f))
                        SessionStatChip("Finished", finishedCount.toString(), Color(0xFFFFC107), Modifier.weight(1f))
                        SessionStatChip("Total", students.size.toString(), Color.Gray, Modifier.weight(1f))
                    }
                }

                // Exam Materials Section (New)
                if (examMaterials.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(16)))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = s.dp(16))
                                .clip(RoundedCornerShape(s.dp(12)))
                                .background(Color(0xFF1FA1F4).copy(alpha = 0.1f))
                                .border(1.dp, Color(0xFF1FA1F4).copy(alpha = 0.3f), RoundedCornerShape(s.dp(12)))
                                .clickable { showMaterials = !showMaterials }
                                .padding(s.dp(12)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Filled.Print, contentDescription = null, tint = Color(0xFF1FA1F4), modifier = Modifier.size(s.dp(20)))
                            Spacer(modifier = Modifier.width(s.dp(12)))
                            Text(
                                text = "Materials to Print (${examMaterials.size})",
                                color = Color.White,
                                fontSize = s.sp(14),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showMaterials) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.Gray
                            )
                        }

                        AnimatedVisibility(visible = showMaterials) {
                            Column(modifier = Modifier.padding(horizontal = s.dp(16))) {
                                examMaterials.forEach { material ->
                                    ExamMaterialCard(material = material)
                                }
                            }
                        }
                    }
                }

                // Master start control
                item {
                    Spacer(modifier = Modifier.height(s.dp(16)))
                    if (students.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(s.dp(100)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No approved deferral requests for this session.", color = Color.Gray, fontSize = s.sp(14))
                        }
                    } else if (!sessionStarted) {
                        Button(
                            onClick = { sessionStarted = true },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(52)),
                            shape = RoundedCornerShape(s.dp(12)),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                        ) {
                            Text(text = "▶ Start All Timers", fontSize = s.sp(16), fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(s.dp(4)))
                        Text(
                            text = "Mark students present first, then start all timers at once",
                            color = Color.Gray, fontSize = s.sp(11),
                            modifier = Modifier.padding(horizontal = s.dp(20))
                        )
                    }
                }

                // Scrollable list of students
                if (students.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(16)))
                        Text(text = "Students", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                        Spacer(modifier = Modifier.height(s.dp(10)))
                    }

                    itemsIndexed(students) { index, student ->
                        StudentExamCard(
                            student = student,
                            sessionStarted = sessionStarted,
                            onTogglePresent = {
                                students = students.toMutableList().also {
                                    it[index] = student.copy(isPresent = !student.isPresent)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(s.dp(8)))
                    }
                }

                if (reportSubmitted) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(12)))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = s.dp(16))
                                .clip(RoundedCornerShape(s.dp(12)))
                                .background(Color(0xFFFFC107).copy(alpha = 0.15f))
                                .padding(s.dp(12)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⚠️ Issue report submitted", color = Color(0xFFFFC107), fontSize = s.sp(13), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Primary session action buttons
                item {
                    Spacer(modifier = Modifier.height(s.dp(20)))

                    Button(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(44)),
                        shape = RoundedCornerShape(s.dp(12)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107))
                    ) {
                        Icon(imageVector = Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(s.dp(18)), tint = Color.Black)
                        Spacer(modifier = Modifier.width(s.dp(8)))
                        Text("Report an Issue", fontSize = s.sp(14), fontWeight = FontWeight.Bold, color = Color.Black)
                    }

                    Spacer(modifier = Modifier.height(s.dp(10)))

                    OutlinedButton(
                        onClick = onContactFaculty,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(44)),
                        shape = RoundedCornerShape(s.dp(12)),
                        border = ButtonDefaults.outlinedButtonBorder.copy(
                            brush = androidx.compose.ui.graphics.SolidColor(Color(0xFF1FA1F4))
                        )
                    ) {
                        Icon(imageVector = Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(s.dp(18)), tint = Color(0xFF1FA1F4))
                        Spacer(modifier = Modifier.width(s.dp(8)))
                        Text("Contact Faculty", fontSize = s.sp(14), fontWeight = FontWeight.Bold, color = Color(0xFF1FA1F4))
                    }

                    Spacer(modifier = Modifier.height(s.dp(10)))

                    if (sessionStarted) {
                        Button(
                            onClick = { showEndDialog = true },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(44)),
                            shape = RoundedCornerShape(s.dp(12)),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336))
                        ) {
                            Text("End Session", fontSize = s.sp(14), fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(s.dp(24)))
                }
            }
        }
    }
}

/** Simple status card for session overview statistics. */
@Composable
fun SessionStatChip(
    label: String,
    count: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(s.dp(10)))
            .background(color.copy(alpha = 0.1f))
            .padding(s.dp(10)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = count, color = color, fontSize = s.sp(20), fontWeight = FontWeight.Bold)
        Text(text = label, color = color, fontSize = s.sp(9))
    }
}

/**
 * Card displaying an uploaded exam file with print controls.
 */
@Composable
fun ExamMaterialCard(material: ExamMaterial) {
    val s = rememberScale()
    val context = LocalContext.current
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = s.dp(6)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        shape = RoundedCornerShape(s.dp(12)),
        border = BorderStroke(1.dp, Color(0xFF2A2A2A))
    ) {
        Row(
            modifier = Modifier.padding(s.dp(12)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = material.courseCode, color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold)
                Text(text = "${material.copiesNeeded} copies needed", color = Color(0xFF4CAF50), fontSize = s.sp(12), fontWeight = FontWeight.SemiBold)
                Text(text = material.fileName, color = Color.Gray, fontSize = s.sp(11), maxLines = 1)
            }
            
            Button(
                onClick = {
                    if (material.fileUrl.isNotEmpty()) {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(material.fileUrl))
                        context.startActivity(intent)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA1F4)),
                shape = RoundedCornerShape(s.dp(8)),
                contentPadding = PaddingValues(horizontal = s.dp(12), vertical = s.dp(6)),
                modifier = Modifier.height(s.dp(36))
            ) {
                Icon(imageVector = Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(s.dp(16)))
                Spacer(modifier = Modifier.width(s.dp(6)))
                Text("Print", fontSize = s.sp(12), fontWeight = FontWeight.Bold)
            }
        }
        
        if (material.instructions.isNotBlank()) {
            HorizontalDivider(color = Color(0xFF2A2A2A), modifier = Modifier.padding(horizontal = s.dp(12)))
            Text(
                text = "Instructions: ${material.instructions}",
                color = Color.Gray,
                fontSize = s.sp(11),
                modifier = Modifier.padding(s.dp(12))
            )
        }
    }
}

/**
 * Detailed card representing a student's state during the exam.
 * 
 * Includes a check-in box, countdown timer, and expandable instructions.
 */
@Composable
fun StudentExamCard(
    student: StudentExamEntry,
    sessionStarted: Boolean,
    onTogglePresent: () -> Unit
) {
    val s = rememberScale()
    var expanded by remember { mutableStateOf(false) }

    val hours = student.remainingSeconds / 3600
    val minutes = (student.remainingSeconds % 3600) / 60
    val seconds = student.remainingSeconds % 60

    // Dynamic timer color based on urgency
    val timerColor = when {
        !sessionStarted -> Color.Gray
        student.remainingSeconds <= 0 -> Color(0xFFF44336)
        student.remainingSeconds <= 300 -> Color(0xFFF44336) // 5 mins left
        student.remainingSeconds <= 900 -> Color(0xFFFFC107) // 15 mins left
        else -> Color(0xFF4CAF50)
    }

    val timeFinished = student.remainingSeconds <= 0 && sessionStarted

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = s.dp(16))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(
                if (timeFinished) Color(0xFFF44336).copy(alpha = 0.08f) else Color(0xFF1E1E1E)
            )
            .border(
                width = if (timeFinished) 1.dp else 0.dp,
                color = if (timeFinished) Color(0xFFF44336).copy(alpha = 0.3f) else Color.Transparent,
                shape = RoundedCornerShape(s.dp(12))
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(s.dp(14)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox for attendance
            Box(
                modifier = Modifier
                    .size(s.dp(24))
                    .clip(RoundedCornerShape(s.dp(6)))
                    .background(if (student.isPresent) Color(0xFF4CAF50) else Color.Transparent)
                    .border(
                        width = if (student.isPresent) 0.dp else 1.5.dp,
                        color = if (student.isPresent) Color.Transparent else Color.Gray,
                        shape = RoundedCornerShape(s.dp(6))
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { onTogglePresent() },
                contentAlignment = Alignment.Center
            ) {
                if (student.isPresent) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(s.dp(16))
                    )
                }
            }

            Spacer(modifier = Modifier.width(s.dp(12)))

            Column(modifier = Modifier.weight(1f)) {
                Text(text = student.name, color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold)
                Text(text = "${student.studentId} • ${student.course}", color = Color.Gray, fontSize = s.sp(10))
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (timeFinished) "TIME UP" else String.format("%02d:%02d:%02d", hours, minutes, seconds),
                    color = timerColor,
                    fontSize = s.sp(14),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(text = "${student.totalMinutes} min total", color = Color.Gray, fontSize = s.sp(9))
            }

            Spacer(modifier = Modifier.width(s.dp(8)))

            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = "View instructions",
                tint = Color.Gray,
                modifier = Modifier.size(s.dp(20))
            )
        }

        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = s.dp(50), end = s.dp(14), bottom = s.dp(14))
                    .clip(RoundedCornerShape(s.dp(8)))
                    .background(Color(0xFF2A2A2A))
                    .padding(s.dp(10))
            ) {
                Column {
                    Text(
                        text = "Exam Instructions",
                        color = Color(0xFF1FA1F4),
                        fontSize = s.sp(11),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(s.dp(4)))
                    Text(
                        text = student.instructions.ifBlank { "No instructions provided." },
                        color = Color.White,
                        fontSize = s.sp(11),
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(s.dp(6)))
                    Text(
                        text = "Time allocated: ${student.totalMinutes} minutes",
                        color = Color.Gray,
                        fontSize = s.sp(10)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ActiveSessionScreenPreview() {
    val s = rememberScale()
    ActiveSessionScreen()
}
