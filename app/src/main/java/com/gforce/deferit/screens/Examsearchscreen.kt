package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.objects.Exam
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.MessageDatabase

/**
 * Screen allowing students to search for and select an exam to defer.
 *
 * This screen provides a search interface to filter exams by name. It identifies
 * exams the student is already enrolled in and flags if a deferral request
 * has already been submitted for a specific exam.
 *
 * @param vm The [DeferralViewModel] managing the list of exams and request states.
 * @param studentId The unique ID of the student searching for exams.
 * @param onBack Callback to return to the previous screen.
 * @param onFinish Callback triggered when the entire selection/form flow is complete.
 * @param onNavigateToHome Callback to jump back to the home dashboard.
 * @param onNavigateToMessages Callback to open the messaging interface.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamSearchScreen(
    vm: DeferralViewModel = viewModel(),
    studentId: String = "",
    onBack: () -> Unit = {},
    onFinish: () -> Unit = {},
    onNavigateToHome: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {}
) {
    val s = rememberScale()
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(1) }
    var selectedExamResult by remember { mutableStateOf<Exam?>(null) }
    var proctorNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val availableExams by vm.availableExams.collectAsState()
    val studentRequests by vm.studentRequests.collectAsState()
    val isLoading by vm.isExamsLoading.collectAsState()

    // Real-time unread message counter for navigation badge
    var unreadMessageCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(studentId) {
        if (studentId.isNotEmpty()) {
            val messageDb = MessageDatabase()
            messageDb.getTotalUnreadCount(studentId) { count ->
                unreadMessageCount = count
            }
        }
    }

    // Refresh exam and request data on screen load
    LaunchedEffect(studentId) {
        vm.loadExams(studentId = studentId)
        if (studentId.isNotEmpty()) {
            vm.loadStudentRequests(studentId)
        }
    }

    // Conditional rendering: Show detail screen if an exam is selected
    if (selectedExamResult != null) {
        val exam = selectedExamResult!!
        val existingRequest = studentRequests.find { req ->
            val reqCode = req.courseCode.trim().lowercase()
            exam.getName().lowercase().contains(reqCode) || reqCode.contains(exam.getName().lowercase().substringBefore(" - "))
        }

        if (existingRequest != null) {
            // Already deferred: show current status
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(exam.getName().take(15) + "...", color = Color.White) },
                        navigationIcon = {
                            IconButton(onClick = { selectedExamResult = null }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
                    )
                },
                containerColor = Color(0xFF121212)
            ) { padding ->
                Column(modifier = Modifier.padding(padding).padding(s.dp(16))) {
                    StudentDeferralStatusCard(request = existingRequest)
                    Spacer(modifier = Modifier.height(s.dp(24)))
                    Text(
                        text = "You have already submitted a deferral request for this exam. Check progress in 'My Deferrals'.",
                        color = Color.Gray,
                        fontSize = s.sp(14),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            // Not deferred: resolve instructor name and show details
            var resolvedInstructor by remember { mutableStateOf("Professor") }
            LaunchedEffect(exam) {
                val proctorId = exam.getProctors().firstOrNull()
                if (proctorId != null && proctorId.isNotEmpty()) {
                    val cached = proctorNames[proctorId]
                    if (cached != null) {
                        resolvedInstructor = cached
                    } else {
                        val result = Database.findUserRobust(proctorId)
                        val name = result?.second?.getName()?.takeIf { it.isNotBlank() }
                            ?: result?.second?.username?.takeIf { it.isNotBlank() }
                            ?: "Professor"
                        resolvedInstructor = name
                        proctorNames = proctorNames + (proctorId to name)
                    }
                }
            }
            ClassDetailScreen(
                vm = vm,
                studentId = studentId,
                classDetail = ClassDetail(
                    code = exam.getName(),
                    instructorName = resolvedInstructor,
                    section = exam.getRoomID().ifEmpty { "Section TBA" },
                    time = "Slot ${exam.getSlot()}",
                    days = exam.getDate(),
                    room = exam.getRoomID(),
                    description = "Details for ${exam.getName()} exam.",
                    exams = listOf(exam.getName()),
                    iconType = ClassIconType.COMPUTER
                ),
                onBack = { selectedExamResult = null },
                onFinish = onFinish
            )
        }
        return
    }

    // Filter and sort exams based on user search
    val sortedExams = remember(searchQuery, availableExams) {
        val filtered = if (searchQuery.isEmpty()) availableExams
        else availableExams.filter { it.getName().contains(searchQuery, ignoreCase = true) }
        filtered.sortedBy { it.getDate() }
    }

    Scaffold(
        containerColor = Color(0xFF121212),
        bottomBar = {
            BottomNavBar(
                selectedTab = 1,
                onHome = onNavigateToHome,
                onSearch = {},
                onMessages = onNavigateToMessages,
                unreadMessageCount = unreadMessageCount
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = s.dp(20))
        ) {
            Spacer(modifier = Modifier.height(s.dp(40)))

            Text(text = "Find Your", color = Color.White, fontSize = s.sp(34), fontWeight = FontWeight.Bold)
            Text(text = "Class.", color = Color(0xFF4A90D9), fontSize = s.sp(34), fontWeight = FontWeight.Bold)

            Spacer(modifier = Modifier.height(s.dp(24)))

            SearchBar(query = searchQuery, onQueryChange = { searchQuery = it })

            Spacer(modifier = Modifier.height(s.dp(24)))

            Text(
                text = if (searchQuery.isEmpty()) "Your Exams & University Exams" else "Results",
                color = Color.White,
                fontSize = s.sp(18),
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF4A90D9))
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(s.dp(8))) {
                    item {
                        Text(text = "Your Exams", color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(s.dp(4)))
                    }
                    items(sortedExams.size) { index ->
                        val exam = sortedExams[index]
                        ExamResultRow(exam = exam, isEnrolled = true, onClick = {
                            selectedExamResult = exam
                            vm.setExam(exam)
                        })
                    }
                }
            }
        }
    }
}

/**
 * A row item representing a search result for an exam.
 *
 * @param exam The [Exam] data to display.
 * @param isEnrolled Whether the student is already enrolled in this course.
 * @param onClick Triggered when the row is tapped.
 */
@Composable
fun ExamResultRow(exam: Exam, isEnrolled: Boolean = false, onClick: () -> Unit = {}) {
    val s = rememberScale()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = s.dp(6)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(s.dp(72)).clip(RoundedCornerShape(s.dp(12))).background(Color(0xB3272727)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = exam.getName().take(4), color = Color.White, fontSize = s.sp(12), fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(s.dp(14)))
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = exam.getName(),
                    color = Color.White,
                    fontSize = s.sp(15),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isEnrolled) {
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(s.dp(6)))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.15f))
                            .padding(horizontal = s.dp(6), vertical = 2.dp)
                    ) {
                        Text(text = "Enrolled", color = Color(0xFF4CAF50), fontSize = s.sp(10), fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(s.dp(3)))
            Text(
                text = "Room: ${exam.getRoomID()}, Date: ${exam.getDate()}",
                color = Color(0xFF888888),
                fontSize = s.sp(12),
                maxLines = 1
            )
        }
    }
}

/**
 * A custom search bar component with a stylized search icon.
 */
@Composable
fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    val s = rememberScale()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(s.dp(12)))
            .background(Color(0xFF2A2A2A))
            .padding(horizontal = s.dp(16), vertical = s.dp(14)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(s.dp(18)).drawBehind { drawSearchIcon() })
        Spacer(modifier = Modifier.width(s.dp(12)))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            textStyle = TextStyle(color = Color.White, fontSize = s.sp(15)),
            cursorBrush = SolidColor(Color(0xFF4A90D9)),
            singleLine = true,
            decorationBox = { innerTextField ->
                if (query.isEmpty()) {
                    Text(text = "Search for your classes", color = Color(0xFF888888), fontSize = s.sp(15))
                }
                innerTextField()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Draws a magnifying glass icon on a Canvas. */
private fun DrawScope.drawSearchIcon() {
    val sw = 2.dp.toPx()
    val c = Color(0xFF888888)
    drawCircle(c, size.minDimension * 0.35f, Offset(size.width * 0.42f, size.height * 0.42f), style = Stroke(sw))
    drawLine(c, Offset(size.width * 0.65f, size.height * 0.65f), Offset(size.width * 0.9f, size.height * 0.9f), sw)
}