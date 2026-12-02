package com.gforce.deferit.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.database.Database
import com.gforce.deferit.objects.Exam
import com.gforce.deferit.viewmodel.AuthViewModel
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.viewmodel.SubmissionStatus
import java.text.SimpleDateFormat
import java.util.*

/**
 * Represents a single academic event (exam) shown in the calendar or list.
 *
 * @property courseCode The code of the course (e.g., "CMPT 395").
 * @property description A brief description or professor name.
 * @property startTime Formatted start time (e.g., "9:00 AM").
 * @property endTime Formatted end time (e.g., "12:00 PM").
 * @property color Theme color based on the course topic.
 * @property badge Optional status text (e.g., "Confirmed", "Pending").
 * @property badgeColor Color for the status badge.
 * @property originalExam Reference to the full [Exam] object.
 * @property roomId Physical room identifier.
 * @property dateStr Scheduled date in "MM/dd/yyyy" format.
 */
data class CourseEvent(
    val courseCode: String,
    val description: String,
    val startTime: String,
    val endTime: String,
    val color: Color,
    val badge: String? = null,
    val badgeColor: Color = Color(0xFF4CAF50),
    val originalExam: Exam? = null,
    val roomId: String = "",
    val dateStr: String = ""
)

/**
 * Groups [CourseEvent]s by their date for the list view.
 */
data class DayGroup(
    val dateLabel: String,
    val dateSortKey: String,
    val isToday: Boolean = false,
    val events: List<CourseEvent>
)

// ── Helpers ───────────────────────────────────────────────────────────────────

/** Determines a consistent theme color based on the course prefix (e.g., CMPT, MATH). */
private fun getTopicColor(courseCode: String): Color {
    val topic = courseCode.split(" ").firstOrNull()?.uppercase() ?: ""
    return when (topic) {
        "CMPT" -> Color(0xFFFFC107)
        "MATH" -> Color(0xFF4CAF50)
        "PHYS" -> Color(0xFF2196F3)
        "BIOL" -> Color(0xFFE91E63)
        "CHEM" -> Color(0xFF9C27B0)
        "PSYC" -> Color(0xFFFF9800)
        "ENGL" -> Color(0xFF00BCD4)
        else   -> Color(0xFF9E9E9E)
    }
}

/** Extracts start and end times from a [TimeSlot] object. */
private fun getTimeForSlot(slot: TimeSlot): Pair<String, String> {
    return if (slot.startTime.isNotEmpty() && slot.endTime.isNotEmpty()) {
        Pair(slot.startTime, slot.endTime)
    } else {
        Pair("TBA", "")
    }
}

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * The primary dashboard for Student users.
 *
 * Features:
 * - Interactive Calendar: View exams by date with color-coded dots.
 * - Exam List: Detailed list of upcoming exams with status badges.
 * - Deferral Tracking: View current status of submitted deferral requests.
 * - Navigation: Access to messaging, search, profile, and account switching.
 *
 * @param authViewModel Manages user session and logout.
 * @param deferralViewModel Manages exam data and deferral request states.
 * @param onNavigateToDeferralRequest Callback to start a new deferral flow.
 * @param onNavigateToDeferralStatus Callback to view all student deferrals.
 * @param onSearch Callback to navigate to the exam search screen.
 * @param onNavigateToMessages Callback to navigate to the conversation list.
 * @param onNavigateToProfile Callback to view student statistics.
 * @param onSwitchAccount Callback to change the active user profile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel? = null,
    deferralViewModel: DeferralViewModel = viewModel(),
    onNavigateToDeferralRequest: (String) -> Unit = {},
    onNavigateToDeferralStatus: () -> Unit = {},
    onNavigateToHome: () -> Unit = {},
    onSearch: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onSwitchAccount: () -> Unit = {}
) {
    val s = rememberScale()
    val user by authViewModel?.user?.collectAsState() ?: remember { mutableStateOf(null) }
    val studentId = user?.uid ?: ""
    val studentRequests by deferralViewModel.studentRequests.collectAsState()
    val availableExams by deferralViewModel.availableExams.collectAsState()
    val isExamsLoading by deferralViewModel.isExamsLoading.collectAsState()
    val submissionStatus by deferralViewModel.submissionStatus.collectAsState()

    // Unread message count
    var unreadMessageCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(studentId) {
        if (studentId.isNotEmpty()) {
            val messageDb = com.gforce.deferit.database.MessageDatabase()
            messageDb.getTotalUnreadCount(studentId) { count ->
                unreadMessageCount = count
            }
        }
    }

    // Calendar State
    var monthOffset by remember { mutableIntStateOf(0) }

    val displayedCal = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }

    val displayedMonth = displayedCal.get(Calendar.MONTH)
    val displayedYear = displayedCal.get(Calendar.YEAR)
    var selectedDay by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) }
    var calendarExpanded by remember { mutableStateOf(false) }

    // Tab state (0: Exams, 1: My Deferrals)
    var selectedTab by remember { mutableIntStateOf(0) }

    var selectedCourseForStatus by remember { mutableStateOf<CourseEvent?>(null) }

    LaunchedEffect(studentId) {
        if (studentId.isNotEmpty()) {
            deferralViewModel.loadStudentRequests(studentId)
            deferralViewModel.loadExams(studentId = studentId)
        }
    }

    val sdfInput = remember { SimpleDateFormat("MM/dd/yyyy", Locale.US) }
    val sdfOutput = remember { SimpleDateFormat("EEEE - MMMM d, yyyy", Locale.US) }

    // Transform raw exams into UI DayGroups
    val dayGroups = remember(availableExams, studentRequests) {
        if (availableExams.isEmpty()) return@remember emptyList<DayGroup>()
        val todayCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val todayDateStr = SimpleDateFormat("MM/dd/yyyy", Locale.US).format(todayCalendar.time)

        availableExams.groupBy { it.getDate() }
            .map { (dateStr, exams) ->
                val isToday = dateStr == todayDateStr
                val date = try { sdfInput.parse(dateStr) } catch (e: Exception) { null }
                val events = exams.map { exam ->
                    val fullName = exam.getName() ?: "Unknown"
                    val displayCode = fullName.substringBefore(" - ")
                    val request = studentRequests.find { req ->
                        val reqCode = req.courseCode.trim().lowercase()
                        fullName.lowercase().contains(reqCode) || reqCode.contains(displayCode.lowercase())
                    }
                    val times = getTimeForSlot(exam.getSlot())
                    CourseEvent(
                        courseCode = displayCode,
                        description = "Loading...",
                        startTime = times.first,
                        endTime = times.second,
                        color = getTopicColor(displayCode),
                        badge = when (request?.status) {
                            "APPROVED" -> "Confirmed"
                            "PENDING" -> "Pending"
                            "DENIED", "REJECTED" -> "Denied"
                            else -> null
                        },
                        badgeColor = when (request?.status) {
                            "APPROVED" -> Color(0xFF4CAF50)
                            "PENDING" -> Color(0xFFFFC107)
                            "DENIED", "REJECTED" -> Color(0xFFF44336)
                            else -> Color(0xFF4CAF50)
                        },
                        originalExam = exam,
                        roomId = exam.getRoomID() ?: "",
                        dateStr = dateStr
                    )
                }
                DayGroup(
                    dateLabel = if (isToday) "Today - ${sdfOutput.format(date ?: Date())}" else sdfOutput.format(date ?: Date()),
                    dateSortKey = dateStr,
                    isToday = isToday,
                    events = events
                )
            }.sortedBy { it.dateSortKey }
    }

    // Build dots map: month -> day -> list of colors (one per exam)
    val dotsByMonthDay: Map<Int, Map<Int, List<Color>>> = remember(dayGroups) {
        val result = mutableMapOf<Int, MutableMap<Int, MutableList<Color>>>()
        dayGroups.forEach { group ->
            group.events.forEach { event ->
                try {
                    val parsed = sdfInput.parse(event.dateStr)
                    if (parsed != null) {
                        val cal = Calendar.getInstance().apply { time = parsed }
                        val month = cal.get(Calendar.MONTH)
                        val day = cal.get(Calendar.DAY_OF_MONTH)
                        val monthMap = result.getOrPut(month) { mutableMapOf() }
                        val dayList = monthMap.getOrPut(day) { mutableListOf() }
                        if (!dayList.contains(event.color)) dayList.add(event.color)
                    }
                } catch (_: Exception) {}
            }
        }
        result.mapValues { (_, v) -> v.mapValues { (_, colors) -> colors.toList() } }
    }

    val currentMonthDots = dotsByMonthDay[displayedMonth] ?: emptyMap()

    // Handle deep navigation to exam details or deferral status
    if (selectedCourseForStatus != null) {
        val event = selectedCourseForStatus!!
        val fullName = event.originalExam?.getName() ?: event.courseCode
        val existingRequest = studentRequests.find { req ->
            val reqCode = req.courseCode.trim().lowercase()
            fullName.lowercase().contains(reqCode) || reqCode.contains(event.courseCode.lowercase())
        }
        if (existingRequest != null && submissionStatus !is SubmissionStatus.Success) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(event.courseCode, color = Color.White) },
                        navigationIcon = {
                            IconButton(onClick = { selectedCourseForStatus = null }) {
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
                        text = "You have already submitted a deferral request for this exam. Its current status is shown above.",
                        color = Color.Gray, fontSize = s.sp(14),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            ClassDetailScreen(
                vm = deferralViewModel,
                studentId = studentId,
                classDetail = ClassDetail(
                    code = fullName,
                    instructorName = event.description,
                    section = "AS01",
                    time = "${event.startTime} - ${event.endTime}",
                    days = event.originalExam?.getDate() ?: "",
                    room = event.roomId,
                    description = "This exam is scheduled in the database. You can request a deferral if you have a valid reason.",
                    exams = listOf(fullName),
                    iconType = ClassIconType.COMPUTER
                ),
                onBack = { selectedCourseForStatus = null },
                onFinish = {
                    selectedCourseForStatus = null
                    deferralViewModel.clearForm()
                    deferralViewModel.loadStudentRequests(studentId)
                }
            )
        }
        return
    }

    Scaffold(
        bottomBar = {
            BottomNavBar(
                onHome = onNavigateToHome,
                onSearch = onSearch,
                onMessages = onNavigateToMessages,
                unreadMessageCount = unreadMessageCount
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(modifier = modifier.fillMaxSize().padding(innerPadding)) {
            // Calendar Component
            CalendarHeader(
                displayedMonth = displayedMonth,
                displayedYear = displayedYear,
                selectedDay = selectedDay,
                calendarExpanded = calendarExpanded,
                onDaySelected = { selectedDay = it },
                onMonthChange = { delta ->
                    monthOffset += delta
                    selectedDay = 1
                },
                onToggleExpand = { calendarExpanded = !calendarExpanded },
                onLogout = { authViewModel?.logout() },
                onSwitchAccount = onSwitchAccount,
                onProfile = onNavigateToProfile,
                onDeferrals = onNavigateToDeferralStatus,
                dotsByDate = currentMonthDots
            )

            // Tab Selection (Exams vs Deferrals)
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF1E1E1E),
                contentColor = Color(0xFF1FA1F4),
                divider = { HorizontalDivider(color = Color(0xFF2A2A2A), thickness = 1.dp) }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            "Exams",
                            color = if (selectedTab == 0) Color(0xFF1FA1F4) else Color.Gray,
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "My Deferrals",
                                color = if (selectedTab == 1) Color(0xFF1FA1F4) else Color.Gray,
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal
                            )
                            val pendingCount = studentRequests.count { it.status.equals("PENDING", ignoreCase = true) }
                            if (pendingCount > 0) {
                                Spacer(modifier = Modifier.width(s.dp(6)))
                                Box(
                                    modifier = Modifier.size(s.dp(20)).clip(CircleShape).background(Color(0xFFFFC107)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = pendingCount.toString(), color = Color.Black, fontSize = s.sp(10), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                )
            }

            // Tab content rendering
            when (selectedTab) {
                0 -> {
                    if (isExamsLoading) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color(0xFF1FA1F4))
                        }
                    } else if (dayGroups.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(s.dp(32)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📚", fontSize = s.sp(48))
                                Spacer(modifier = Modifier.height(s.dp(16)))
                                Text("No upcoming exams", color = Color.White, fontSize = s.sp(18), fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(s.dp(8)))
                                Text("Your enrolled exams will appear here.", color = Color.Gray, fontSize = s.sp(14), textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = s.dp(16)),
                            contentPadding = PaddingValues(bottom = s.dp(16))
                        ) {
                            dayGroups.forEach { group ->
                                item {
                                    Text(
                                        text = group.dateLabel,
                                        color = if (group.isToday) Color(0xFF1FA1F4) else Color.Gray,
                                        fontSize = s.sp(14),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = s.dp(12))
                                    )
                                }
                                items(group.events) { event ->
                                    CourseCard(event = event, onClick = { selectedCourseForStatus = event })
                                    Spacer(modifier = Modifier.height(s.dp(12)))
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (studentRequests.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(s.dp(32)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📋", fontSize = s.sp(48))
                                Spacer(modifier = Modifier.height(s.dp(16)))
                                Text("No deferral requests", color = Color.White, fontSize = s.sp(18), fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(s.dp(8)))
                                Text("Your deferral requests will appear here once submitted.", color = Color.Gray, fontSize = s.sp(14), textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = s.dp(16)),
                            contentPadding = PaddingValues(vertical = s.dp(12))
                        ) {
                            items(studentRequests) { request ->
                                StudentDeferralStatusCard(request = request)
                                Spacer(modifier = Modifier.height(s.dp(12)))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * An interactive calendar header that allows month-to-month navigation.
 *
 * @param displayedMonth The index of the month currently shown (0-11).
 * @param displayedYear The current year shown.
 * @param selectedDay The day of the month currently selected.
 * @param calendarExpanded If true, shows the full month grid; otherwise shows one week.
 * @param dotsByDate A map linking day indices to a list of exam colors for that day.
 */
@Composable
fun CalendarHeader(
    displayedMonth: Int,
    displayedYear: Int,
    selectedDay: Int,
    calendarExpanded: Boolean,
    onDaySelected: (Int) -> Unit,
    onMonthChange: (Int) -> Unit,
    onToggleExpand: () -> Unit,
    onLogout: () -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    onProfile: () -> Unit = {},
    onDeferrals: () -> Unit = {},
    dotsByDate: Map<Int, List<Color>> = emptyMap()
) {
    val s = rememberScale()
    var menuExpanded by remember { mutableStateOf(false) }
    var dragAccumV by remember { mutableStateOf(0f) }
    val userInitials = rememberUserInitials()

    val chevronRotation by animateFloatAsState(
        targetValue = if (calendarExpanded) 180f else 0f,
        animationSpec = tween(300),
        label = "chevron"
    )

    val monthName = remember(displayedMonth, displayedYear) {
        val tempCal = Calendar.getInstance()
        tempCal.set(Calendar.YEAR, displayedYear)
        tempCal.set(Calendar.MONTH, displayedMonth)
        tempCal.set(Calendar.DAY_OF_MONTH, 1)
        SimpleDateFormat("MMMM", Locale.getDefault()).format(tempCal.time)
    }

    // Build the grid of dates for the month
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, displayedYear)
        set(Calendar.MONTH, displayedMonth)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val totalDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val startOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val weeks = (0 until 6).map { week ->
        (0 until 7).map { dow ->
            val day = week * 7 + dow - startOffset + 1
            if (day in 1..totalDays) day else null
        }
    }.filter { week -> week.any { it != null } }

    // Logic to determine which week to show in collapsed mode
    val todayCal = Calendar.getInstance()
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
    val isCurrentMonth = displayedMonth == todayMonth && displayedYear == todayYear

    val weekCal = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.YEAR, displayedYear)
        set(Calendar.MONTH, displayedMonth)
        set(Calendar.DAY_OF_MONTH, if (isCurrentMonth) todayDay else 1)
    }
    weekCal.add(Calendar.DAY_OF_MONTH, -(weekCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY))
    val weekDates = (0..6).map {
        val d = weekCal.get(Calendar.DAY_OF_MONTH)
        val m = weekCal.get(Calendar.MONTH)
        weekCal.add(Calendar.DAY_OF_MONTH, 1)
        if (m == displayedMonth) d else null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1E1E1E))
            .animateContentSize(animationSpec = tween(300))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { dragAccumV = 0f },
                    onDragCancel = { dragAccumV = 0f },
                    onVerticalDrag = { _, delta ->
                        dragAccumV += delta
                        if (dragAccumV > 40f && !calendarExpanded) { onToggleExpand(); dragAccumV = 0f }
                        if (dragAccumV < -40f && calendarExpanded) { onToggleExpand(); dragAccumV = 0f }
                    }
                )
            }
            .padding(s.dp(16))
    ) {
        // Month navigation row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChange(-1) }, modifier = Modifier.size(s.dp(32))) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = Color.Gray,
                        modifier = Modifier.size(s.dp(20))
                    )
                }
                Text(
                    text = monthName,
                    color = Color.White,
                    fontSize = s.sp(24),
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Expand",
                    tint = Color.White,
                    modifier = Modifier
                        .size(s.dp(24))
                        .rotate(chevronRotation)
                        .clickable { onToggleExpand() }
                )
                IconButton(onClick = { onMonthChange(1) }, modifier = Modifier.size(s.dp(32))) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = Color.Gray,
                        modifier = Modifier.size(s.dp(20))
                    )
                }
            }
            Box {
                ProfileInitialsIcon(
                    initials = userInitials,
                    size = 32,
                    onClick = { menuExpanded = true }
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(Color(0xFF2C2C2C))
                ) {
                    DropdownMenuItem(
                        text = { Text("My Profile", color = Color.White) },
                        onClick = { menuExpanded = false; onProfile() }
                    )
                    DropdownMenuItem(
                        text = { Text("Switch Account", color = Color.White) },
                        onClick = { menuExpanded = false; onSwitchAccount() }
                    )
                    DropdownMenuItem(
                        text = { Text("Logout", color = Color(0xFFF44336)) },
                        onClick = { menuExpanded = false; onLogout() }
                    )
                }
            }
        }

        Text(text = displayedYear.toString(), color = Color.Gray, fontSize = s.sp(14))
        Spacer(modifier = Modifier.height(s.dp(16)))

        // Day of week labels (Su, M, Tu, etc.)
        val dayLabels = listOf("Su", "M", "Tu", "W", "Th", "F", "Sa")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            dayLabels.forEach { day ->
                Text(text = day, color = Color.Gray, fontSize = s.sp(12), modifier = Modifier.width(s.dp(36)), textAlign = TextAlign.Center)
            }
        }

        Spacer(modifier = Modifier.height(s.dp(8)))

        if (!calendarExpanded) {
            // Collapsed: Week view
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                weekDates.forEach { date ->
                    if (date != null) {
                        CalendarDayCell(
                            date = date,
                            isSelected = date == selectedDay,
                            isToday = isCurrentMonth && date == todayDay,
                            dots = dotsByDate[date] ?: emptyList(),
                            onClick = { onDaySelected(date) }
                        )
                    } else {
                        Box(modifier = Modifier.width(s.dp(36)).height(s.dp(44)))
                    }
                }
            }
        } else {
            // Expanded: Full month grid
            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    week.forEach { date ->
                        if (date != null) {
                            CalendarDayCell(
                                date = date,
                                isSelected = date == selectedDay,
                                isToday = isCurrentMonth && date == todayDay,
                                dots = dotsByDate[date] ?: emptyList(),
                                onClick = { onDaySelected(date) }
                            )
                        } else {
                            Box(modifier = Modifier.width(s.dp(36)).height(s.dp(44)))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        }

        Spacer(modifier = Modifier.height(s.dp(8)))

        // Drag handle for expansion
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(s.dp(40))
                    .height(s.dp(4))
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.Gray)
                    .clickable { onToggleExpand() }
            )
        }
    }
}

/** Represents a single day in the calendar grid. */
@Composable
private fun CalendarDayCell(
    date: Int,
    isSelected: Boolean,
    isToday: Boolean,
    dots: List<Color>,
    onClick: () -> Unit
) {
    val s = rememberScale()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(s.dp(36)).clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(s.dp(32))
                .clip(CircleShape)
                .background(
                    when {
                        isSelected -> Color(0xFF1FA1F4)
                        isToday -> Color(0xFF1FA1F4).copy(alpha = 0.2f)
                        else -> Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.toString(),
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
            )
        }
        if (dots.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                dots.take(3).forEach { color ->
                    Box(modifier = Modifier.size(s.dp(4)).clip(CircleShape).background(color))
                }
            }
        } else {
            Spacer(modifier = Modifier.height(s.dp(4)))
        }
    }
}

/**
 * A stylized card displaying details about an academic exam.
 *
 * @param event Data for the event to be displayed.
 * @param onClick Triggered when the card is tapped to view details.
 */
@Composable
fun CourseCard(event: CourseEvent, onClick: () -> Unit) {
    val s = rememberScale()
    var instructorName by remember { mutableStateOf("Loading...") }

    // Fetch the instructor's display name from the database
    LaunchedEffect(event.originalExam) {
        val instructorId = event.originalExam?.getInstructorId()?.takeIf { it.isNotEmpty() }
        val proctorId = instructorId ?: event.originalExam?.getProctors()?.firstOrNull()
        if (proctorId != null) {
            val result = Database.findUserRobust(proctorId)
            if (result != null) {
                val u = result.second
                instructorName = u.getName().takeIf { it.isNotBlank() }
                    ?: u.username?.takeIf { it.isNotBlank() }
                            ?: "Professor"
            } else {
                instructorName = "Professor"
            }
        } else {
            instructorName = "Professor"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(s.dp(16)))
            .background(Color(0xFF1E1E1E))
            .clickable { onClick() }
            .padding(s.dp(16)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(s.dp(4)).height(s.dp(64)).clip(RoundedCornerShape(2.dp)).background(event.color))
        Spacer(modifier = Modifier.width(s.dp(16)))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = event.courseCode, color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold)
                if (event.badge != null) {
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Box(modifier = Modifier.clip(RoundedCornerShape(s.dp(8))).background(event.badgeColor.copy(alpha = 0.15f)).padding(horizontal = s.dp(8), vertical = s.dp(3))) {
                        Text(text = event.badge, color = event.badgeColor, fontSize = s.sp(10), fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(text = instructorName, color = Color.White.copy(alpha = 0.7f), fontSize = s.sp(12), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(s.dp(4)))
            Row {
                Text(text = event.startTime, color = Color.White, fontSize = s.sp(12), fontWeight = FontWeight.Bold)
                if (event.endTime.isNotEmpty()) Text(text = " - ${event.endTime}", color = Color.Gray, fontSize = s.sp(12))
                if (event.roomId.isNotEmpty()) {
                    Text(text = "  •  ", color = Color.Gray, fontSize = s.sp(12))
                    Text(text = "Room ${event.roomId}", color = Color.Gray, fontSize = s.sp(12))
                }
            }
        }
        Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "View", tint = Color.Gray)
    }
}

/**
 * Standard bottom navigation bar for the student interface.
 */
@Composable
fun BottomNavBar(
    selectedTab: Int = 0,
    onHome: () -> Unit = {},
    onSearch: () -> Unit = {},
    onMessages: () -> Unit = {},
    unreadMessageCount: Int = 0
) {
    val s = rememberScale()
    NavigationBar(
        containerColor = Color(0xFF1E1E1E),
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = onHome,
            icon = {
                Box(
                    modifier = Modifier
                        .size(if (selectedTab == 0) s.dp(40) else s.dp(24))
                        .clip(CircleShape)
                        .background(if (selectedTab == 0) Color(0xFF1FA1F4) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Filled.Home, contentDescription = "Home", tint = Color.White, modifier = Modifier.size(s.dp(24)))
                }
            },
            label = { Text("Home", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = onSearch,
            icon = {
                Box(
                    modifier = Modifier
                        .size(if (selectedTab == 1) s.dp(40) else s.dp(24))
                        .clip(CircleShape)
                        .background(if (selectedTab == 1) Color(0xFF1FA1F4) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(s.dp(24)))
                }
            },
            label = { Text("Search", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = onMessages,
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadMessageCount > 0) {
                            Badge(containerColor = Color(0xFFF44336)) {
                                Text(text = unreadMessageCount.toString(), color = Color.White, fontSize = s.sp(9))
                            }
                        }
                    }
                ) {
                    Icon(imageVector = Icons.Outlined.ChatBubbleOutline, contentDescription = "Messages", tint = Color.White, modifier = Modifier.size(s.dp(24)))
                }
            },
            label = { Text("Messages", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun HomeScreenPreview() {
    val s = rememberScale()
    HomeScreen()
}