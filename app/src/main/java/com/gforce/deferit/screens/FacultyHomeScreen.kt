package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.MessageDatabase
import com.gforce.deferit.viewmodel.AuthViewModel
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

/**
 * Represents a quick action button on the dashboard.
 * @property title The label of the action.
 * @property count A numeric indicator (e.g., number of pending requests).
 * @property emoji A visual icon representing the action.
 * @property color Theme color for the action's background/accents.
 */
data class QuickAction(
    val title: String,
    val count: Int,
    val emoji: String,
    val color: Color
)

/**
 * Represents an entry in the recent activity feed.
 * @property type Category of activity (e.g., "deferral").
 * @property title Main title (e.g., Course Code).
 * @property subtitle Detailed description (e.g., Student Name and Reason).
 * @property time Human-readable relative time (e.g., "2h ago").
 * @property statusColor Color representing the current status.
 * @property statusText Label for the current status (e.g., "PENDING").
 */
data class ActivityItem(
    val type: String,
    val title: String,
    val subtitle: String,
    val time: String,
    val statusColor: Color,
    val statusText: String
)

/**
 * The primary dashboard for Faculty users.
 *
 * This screen provides a centralized view for professors to:
 * - See an overview of their upcoming exams.
 * - Monitor pending deferral requests for their courses.
 * - Access quick actions like uploading exam copies or viewing the proctoring schedule.
 * - View a live activity feed of recent deferral status changes.
 *
 * It uses real-time listeners to keep counts and activity items synchronized with the database.
 *
 * @param authViewModel Manages the faculty user's session and identity.
 * @param onNavigateToProctoring Callback to view the proctoring/scheduling screen.
 * @param onNavigateToMessages Callback to access the conversation list.
 * @param onNavigateToExams Callback to view the full list of courses/exams.
 * @param onNavigateToDeferrals Callback to review pending deferral requests.
 * @param onNavigateToUploadExam Callback to upload digital exam materials.
 * @param onSwitchAccount Callback to change the active user profile.
 */
@Composable
fun FacultyHomeScreen(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel? = null,
    onNavigateToProctoring: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
    onNavigateToExams: () -> Unit = {},
    onNavigateToDeferrals: () -> Unit = {},
    onNavigateToUploadExam: () -> Unit = {},
    onSwitchAccount: () -> Unit = {}
) {
    val s = rememberScale()
    var activityItems by remember { mutableStateOf<List<ActivityItem>>(emptyList()) }
    var pendingCount by remember { mutableIntStateOf(0) }
    var upcomingExamCount by remember { mutableIntStateOf(0) }

    val facultyUser by authViewModel?.user?.collectAsState() ?: remember { mutableStateOf(null) }
    val facultyUid = facultyUser?.uid ?: ""

    // Resolve the faculty's internal database ID and display name
    var facultyInternalId by remember { mutableStateOf("") }
    var facultyName by remember { mutableStateOf("Professor") }
    LaunchedEffect(facultyUid) {
        if (facultyUid.isNotEmpty()) {
            val result = Database.findUserRobust(facultyUid)
            facultyInternalId = result?.first ?: facultyUid
            val name = result?.second?.getName()?.takeIf { it.isNotBlank() }
                ?: result?.second?.username?.takeIf { it.isNotBlank() }
                ?: "Professor"
            facultyName = name
        }
    }

    // Fetch count of upcoming exams specifically assigned to this faculty member
    LaunchedEffect(facultyUid) {
        if (facultyUid.isEmpty()) return@LaunchedEffect
        val uni = Database.getUniversitySimple("Grant MacEwan University")
        val internalId = Database.findUserRobust(facultyUid)?.first ?: facultyUid
        val allExams = uni?.getRooms()
            ?.flatMap { it.getExams() }
            ?.distinctBy { it.getExamID() }
            ?: emptyList()

        val sdf = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)
        val today = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.time

        upcomingExamCount = allExams.count { exam ->
            val isInstructor = exam.getInstructorId() == facultyUid || exam.getInstructorId() == internalId
            val isFuture = try {
                val examDate = sdf.parse(exam.getDate())
                examDate != null && !examDate.before(today)
            } catch (e: Exception) { false }
            isInstructor && isFuture
        }
    }

    // Real-time listener for deferral requests relevant to this faculty member
    LaunchedEffect(facultyInternalId) {
        Firebase.database.reference.child("deferral_requests")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val items = mutableListOf<ActivityItem>()
                    var pending = 0
                    for (child in snapshot.children) {
                        val requestFacultyId = child.child("facultyId").getValue(String::class.java) ?: ""
                        val requestOriginalInstructorId = child.child("originalInstructorId").getValue(String::class.java) ?: ""
                        
                        // Security/Filtering: Only show requests where this user is the primary or original instructor
                        if (facultyInternalId.isNotEmpty() &&
                            requestFacultyId != facultyInternalId &&
                            requestFacultyId != facultyUid &&
                            requestOriginalInstructorId != facultyInternalId &&
                            requestOriginalInstructorId != facultyUid) {
                            continue
                        }

                        val status = child.child("status").getValue(String::class.java) ?: ""
                        val courseCode = child.child("courseCode").getValue(String::class.java) ?: ""
                        val reason = child.child("reasonCategory").getValue(String::class.java) ?: ""
                        val details = child.child("additionalDetails").getValue(String::class.java) ?: ""
                        val timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L

                        if (status == "PENDING") pending++

                        val statusColor = when (status) {
                            "APPROVED" -> Color(0xFF4CAF50)
                            "DENIED", "REJECTED" -> Color(0xFFF44336)
                            else -> Color(0xFFFFC107)
                        }

                        val timeStr = if (timestamp > 0) {
                            val diff = System.currentTimeMillis() - timestamp
                            when {
                                diff < 3600000 -> "${diff / 60000}m ago"
                                diff < 86400000 -> "${diff / 3600000}h ago"
                                else -> "${diff / 86400000}d ago"
                            }
                        } else ""

                        items.add(ActivityItem(
                            type = "deferral",
                            title = courseCode,
                            subtitle = "$reason — $details".trim().trimEnd('—', ' '),
                            time = timeStr,
                            statusColor = statusColor,
                            statusText = status
                        ))
                    }
                    items.sortByDescending { it.time }
                    activityItems = items.take(10)
                    pendingCount = pending
                }

                override fun onCancelled(error: DatabaseError) {}
            })
    }

    // Messaging badge counter
    var unreadMessageCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(facultyUid) {
        if (facultyUid.isNotEmpty()) {
            val messageDb = MessageDatabase()
            messageDb.getTotalUnreadCount(facultyUid) { count ->
                unreadMessageCount = count
            }
        }
    }

    val quickActions = listOf(
        QuickAction("Upcoming Exams", upcomingExamCount, "📝", Color(0xFF1FA1F4)),
        QuickAction("Deferral Requests", pendingCount, "📋", Color(0xFFFFC107)),
        QuickAction("Upload Exam", 0, "📤", Color(0xFF4CAF50))
    )

    Scaffold(
        bottomBar = {
            FacultyBottomNavBar(
                selectedTab = 0,
                onHomeClick = {},
                onProctoringClick = onNavigateToProctoring,
                onMessagesClick = onNavigateToMessages,
                unreadMessageCount = unreadMessageCount
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header with User Initials
            item {
                FacultyHeader(
                    facultyName = facultyName,
                    onLogout = { authViewModel?.logout() },
                    onSwitchAccount = onSwitchAccount
                )
            }

            // Quick Navigation Grid
            item {
                Spacer(modifier = Modifier.height(s.dp(20)))
                Text(
                    text = "Quick Actions",
                    color = Color.White,
                    fontSize = s.sp(16),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = s.dp(16))
                )
                Spacer(modifier = Modifier.height(s.dp(12)))
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = s.dp(16)),
                    horizontalArrangement = Arrangement.spacedBy(s.dp(12))
                ) {
                    quickActions.forEachIndexed { index, action ->
                        QuickActionCard(
                            action = action,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                when (index) {
                                    0 -> onNavigateToExams()
                                    1 -> onNavigateToDeferrals()
                                    2 -> onNavigateToUploadExam()
                                }
                            }
                        )
                    }
                }
            }

            // Recent Activity Feed
            item {
                Spacer(modifier = Modifier.height(s.dp(24)))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = s.dp(16)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity",
                        color = Color.White,
                        fontSize = s.sp(16),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "See all",
                        color = Color(0xFF1FA1F4),
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onNavigateToDeferrals() }
                    )
                }
                Spacer(modifier = Modifier.height(s.dp(12)))
            }

            if (activityItems.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(s.dp(100)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No recent activity found.", color = Color.Gray, fontSize = s.sp(14))
                    }
                }
            } else {
                items(activityItems) { item ->
                    ActivityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        time = item.time,
                        statusColor = item.statusColor,
                        statusText = item.statusText,
                        onClick = onNavigateToDeferrals
                    )
                    Spacer(modifier = Modifier.height(s.dp(8)))
                }
            }

            item {
                Spacer(modifier = Modifier.height(s.dp(16)))
            }
        }
    }
}

/** Header for the Faculty Dashboard. Shows welcome message and user profile menu. */
@Composable
fun FacultyHeader(
    facultyName: String = "Professor",
    onLogout: () -> Unit = {},
    onSwitchAccount: () -> Unit = {}
) {
    val s = rememberScale()
    var expanded by remember { mutableStateOf(false) }
    val userInitials = rememberUserInitials()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1E1E1E))
            .padding(horizontal = s.dp(16), vertical = s.dp(20)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Welcome back,",
                color = Color.Gray,
                fontSize = s.sp(14)
            )
            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(
                text = facultyName,
                color = Color.White,
                fontSize = s.sp(26),
                fontWeight = FontWeight.Bold
            )
        }
        Box {
            ProfileInitialsIcon(
                initials = userInitials,
                size = 40,
                onClick = { expanded = true }
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Color(0xFF2C2C2C))
            ) {
                DropdownMenuItem(
                    text = { Text("Switch Account", color = Color.White) },
                    onClick = {
                        expanded = false
                        onSwitchAccount()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Logout", color = Color(0xFFF44336)) },
                    onClick = {
                        expanded = false
                        onLogout()
                    }
                )
            }
        }
    }
}

/** A card representing a primary action for the faculty member. */
@Composable
fun QuickActionCard(
    action: QuickAction,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val s = rememberScale()
    Column(
        modifier = modifier
            .height(s.dp(110))
            .clip(RoundedCornerShape(s.dp(16)))
            .background(Color(0xFF1E1E1E))
            .clickable { onClick() }
            .padding(s.dp(12)),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = action.emoji,
                fontSize = s.sp(24)
            )
            Box(
                modifier = Modifier
                    .size(s.dp(28))
                    .clip(CircleShape)
                    .background(action.color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = action.count.toString(),
                    color = action.color,
                    fontSize = s.sp(12),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = action.title,
            color = Color.White,
            fontSize = s.sp(12),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A card representing an item in the activity feed (e.g., a status change on a deferral). */
@Composable
fun ActivityCard(
    title: String,
    subtitle: String,
    time: String,
    statusColor: Color,
    statusText: String,
    onClick: () -> Unit = {}
) {
    val s = rememberScale()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = s.dp(16))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(Color(0xFF1E1E1E))
            .clickable { onClick() }
            .padding(s.dp(14)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(s.dp(4))
                .height(s.dp(50))
                .clip(RoundedCornerShape(2.dp))
                .background(statusColor)
        )

        Spacer(modifier = Modifier.width(s.dp(12)))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = s.sp(14),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(s.dp(8)))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(s.dp(8)))
                        .background(statusColor.copy(alpha = 0.15f))
                        .padding(horizontal = s.dp(8), vertical = 2.dp)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = s.sp(10),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(s.dp(4)))

            Text(
                text = subtitle,
                color = Color.Gray,
                fontSize = s.sp(12),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(s.dp(4)))

            Text(
                text = time,
                color = Color.Gray.copy(alpha = 0.7f),
                fontSize = s.sp(10)
            )
        }

        Spacer(modifier = Modifier.width(s.dp(8)))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "View",
            tint = Color.Gray,
            modifier = Modifier.size(s.dp(20))
        )
    }
}

/** Standard bottom navigation bar for the Faculty interface. */
@Composable
fun FacultyBottomNavBar(
    selectedTab: Int = 0,
    onHomeClick: () -> Unit = {},
    onProctoringClick: () -> Unit = {},
    onMessagesClick: () -> Unit = {},
    unreadMessageCount: Int = 0
) {
    val s = rememberScale()
    NavigationBar(
        containerColor = Color(0xFF1E1E1E),
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = onHomeClick,
            icon = {
                Box(
                    modifier = Modifier
                        .size(if (selectedTab == 0) s.dp(40) else s.dp(24))
                        .clip(CircleShape)
                        .background(if (selectedTab == 0) Color(0xFF1FA1F4) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = "Home",
                        tint = Color.White,
                        modifier = Modifier.size(s.dp(24))
                    )
                }
            },
            label = { Text("Home", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = onProctoringClick,
            icon = {
                Box(
                    modifier = Modifier
                        .size(if (selectedTab == 1) s.dp(40) else s.dp(24))
                        .clip(CircleShape)
                        .background(if (selectedTab == 1) Color(0xFF1FA1F4) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = android.R.drawable.ic_menu_my_calendar),
                        contentDescription = "Proctoring",
                        tint = Color.White,
                        modifier = Modifier.size(s.dp(24))
                    )
                }
            },
            label = { Text("Proctoring", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = onMessagesClick,
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadMessageCount > 0) {
                            Badge(
                                containerColor = Color(0xFFF44336),
                                contentColor = Color.White
                            ) {
                                Text(
                                    text = if (unreadMessageCount > 9) "9+" else unreadMessageCount.toString(),
                                    fontSize = s.sp(9),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Messages",
                        tint = Color.White,
                        modifier = Modifier.size(s.dp(24))
                    )
                }
            },
            label = { Text("Messages", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun FacultyHomeScreenPreview() {
    val s = rememberScale()
    FacultyHomeScreen()
}