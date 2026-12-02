package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.Database
import com.gforce.deferit.objects.Exam

/**
 * Screen for faculty members to view a list of courses they are currently instructing.
 *
 * This screen fetches all exams from the university database and filters them based on
 * the instructor ID. It distinguishes between upcoming and completed exams.
 *
 * @param facultyId The unique identifier of the professor.
 * @param onBack Callback to return to the previous screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacultyMyCoursesScreen(
    facultyId: String = "",
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    var myExams by remember { mutableStateOf<List<Exam>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(facultyId) {
        if (facultyId.isEmpty()) {
            isLoading = false
            return@LaunchedEffect
        }
        try {
            // Resolve to internal ID to ensure all assignments are captured
            val result = Database.findUserRobust(facultyId)
            val internalId = result?.first ?: facultyId

            val uni = Database.getUniversitySimple("Grant MacEwan University")
            val allExams = uni?.getRooms()
                ?.flatMap { it.getExams() }
                ?.distinctBy { it.getExamID() }
                ?: emptyList()

            // Filter to exams where this faculty is the designated instructor
            myExams = allExams.filter { exam ->
                val examInstructorId = exam.getInstructorId()
                examInstructorId == facultyId || examInstructorId == internalId
            }.sortedBy { exam ->
                try {
                    java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US).parse(exam.getDate())
                } catch (e: Exception) { null }
            }
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Courses", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        containerColor = Color(0xFF121212)
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1FA1F4))
            }
        } else if (myExams.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No courses assigned", color = Color.White, fontSize = s.sp(18), fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    Text(
                        "Your instructor ID hasn't been linked to any exams yet.\nAsk an admin to assign you to your courses.",
                        color = Color.Gray,
                        fontSize = s.sp(13),
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(s.dp(16)),
                verticalArrangement = Arrangement.spacedBy(s.dp(12))
            ) {
                items(myExams) { exam ->
                    FacultyExamCard(exam = exam)
                }
            }
        }
    }
}

/**
 * A card component displaying details for a single exam from the faculty's perspective.
 *
 * Shows the course code, name, scheduled date, time slot, and room.
 * Includes a status badge indicating if the exam is "Upcoming" or "Completed".
 *
 * @param exam The [Exam] object to display.
 */
@Composable
fun FacultyExamCard(exam: Exam) {
    val s = rememberScale()
    val sdfInput = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)
    val sdfDisplay = java.text.SimpleDateFormat("EEEE, MMMM d, yyyy", java.util.Locale.US)
    val displayDate = try {
        val parsed = sdfInput.parse(exam.getDate())
        if (parsed != null) sdfDisplay.format(parsed) else exam.getDate()
    } catch (e: Exception) { exam.getDate() }

    val slotLabel = when (exam.getSlotInt()) {
        1 -> "9:00 AM - 12:00 PM"
        2 -> "1:00 PM - 4:00 PM"
        3 -> "5:00 PM - 8:00 PM"
        else -> "TBA"
    }

    val courseCode = exam.getName().substringBefore(" - ")
    val courseName = exam.getName().substringAfter(" - ", "")

    // Determine if the exam is in the past
    val isPast = try {
        val examDate = sdfInput.parse(exam.getDate())
        val today = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.time
        examDate != null && examDate.before(today)
    } catch (e: Exception) { false }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(s.dp(16)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
    ) {
        Row(modifier = Modifier.padding(s.dp(16))) {
            // Color bar
            Box(
                modifier = Modifier
                    .width(s.dp(4))
                    .height(s.dp(80))
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (isPast) Color.Gray
                        else when (courseCode.split(" ").firstOrNull()?.uppercase()) {
                            "CMPT" -> Color(0xFFFFC107)
                            "MATH" -> Color(0xFF4CAF50)
                            "PHYS" -> Color(0xFF2196F3)
                            "BIOL" -> Color(0xFFE91E63)
                            "CHEM" -> Color(0xFF9C27B0)
                            else -> Color(0xFF1FA1F4)
                        }
                    )
            )

            Spacer(modifier = Modifier.width(s.dp(14)))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = courseCode,
                        color = if (isPast) Color.Gray else Color.White,
                        fontSize = s.sp(18),
                        fontWeight = FontWeight.Bold
                    )
                    if (isPast) {
                        Surface(
                            color = Color.Gray.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(s.dp(8))
                        ) {
                            Text(
                                "Completed",
                                color = Color.Gray,
                                fontSize = s.sp(10),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = s.dp(8), vertical = s.dp(3))
                            )
                        }
                    } else {
                        Surface(
                            color = Color(0xFF4CAF50).copy(alpha = 0.15f),
                            shape = RoundedCornerShape(s.dp(8))
                        ) {
                            Text(
                                "Upcoming",
                                color = Color(0xFF4CAF50),
                                fontSize = s.sp(10),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = s.dp(8), vertical = s.dp(3))
                            )
                        }
                    }
                }

                if (courseName.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = courseName, color = Color.Gray, fontSize = s.sp(13))
                }

                Spacer(modifier = Modifier.height(s.dp(8)))

                Text(text = displayDate, color = if (isPast) Color.Gray else Color.White, fontSize = s.sp(13))
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "$slotLabel  •  Room ${exam.getRoomID()}", color = Color.Gray, fontSize = s.sp(12))
            }
        }
    }
}