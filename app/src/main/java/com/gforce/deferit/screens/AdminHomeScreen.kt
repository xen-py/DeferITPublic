// AdminHomeScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.DeferralRequest
import com.gforce.deferit.database.MessageDatabase
import com.gforce.deferit.viewmodel.AuthViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import com.google.firebase.Firebase

/**
 * The primary dashboard for Administrators.
 *
 * This screen provides a high-level overview of all deferral requests in the system.
 * It features real-time analytics including:
 * - Total, Approved, Pending, and Denied request counts.
 * - Categorized charts (Deferrals by Course, Reason, and Student).
 * - Navigation to role management and AI-powered analytics.
 *
 * It uses a [DisposableEffect] to manage real-time listeners for [DeferralRequest]s
 * and a one-time lookup for student names to ensure the dashboard stays up-to-date.
 *
 * @param modifier Modifier for the root layout.
 * @param authViewModel Manages authentication and session logic.
 * @param onNavigateToSchedule Callback to navigate to the proctor assignment/scheduling screen.
 * @param onNavigateToMessages Callback to navigate to the admin's conversation list.
 * @param onNavigateToRoles Callback to navigate to the role management screen.
 * @param onSwitchAccount Callback to switch between saved admin profiles.
 * @param onNavigateToAiAnalytics Callback to navigate to the AI trend analysis screen.
 */
@Composable
fun AdminHomeScreen(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel? = null,
    onNavigateToSchedule: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
    onNavigateToRoles: () -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    onNavigateToAiAnalytics: () -> Unit = {},
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        val fakeDeferrals = listOf(
            DeferralRequest(studentId = "s001", studentName = "Sarah Johnson", courseCode = "CMPT 395", examType = "Midterm", examDate = "Feb 10, 2026", reasonCategory = "Medical", status = "Approved"),
            DeferralRequest(studentId = "s002", studentName = "Alex Turner", courseCode = "BIOL 107", examType = "Lab Exam", examDate = "Feb 12, 2026", reasonCategory = "Family Emergency", status = "Pending"),
            DeferralRequest(studentId = "s003", studentName = "Jordan Lee", courseCode = "PHYS 126", examType = "Final Exam", examDate = "Feb 15, 2026", reasonCategory = "Medical", status = "Denied"),
            DeferralRequest(studentId = "s004", studentName = "Emily Chen", courseCode = "CMPT 395", examType = "Quiz 3", examDate = "Feb 8, 2026", reasonCategory = "Religious", status = "Approved")
        )
        AdminHomeScreenContent(
            deferrals = fakeDeferrals,
            isLoading = false,
            modifier = modifier,
            onNavigateToSchedule = onNavigateToSchedule,
            onNavigateToMessages = onNavigateToMessages,
            onNavigateToRoles = onNavigateToRoles,
            onLogout = {},
            onSwitchAccount = onSwitchAccount,
            onNavigateToAiAnalytics = onNavigateToAiAnalytics,
            unreadMessageCount = 0
        )
        return
    }

    var deferrals by remember { mutableStateOf<List<DeferralRequest>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var unreadMessageCount by remember { mutableIntStateOf(0) }

    // Fetch unread message count once on launch
    LaunchedEffect(Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (uid.isNotEmpty()) {
            MessageDatabase().getTotalUnreadCount(uid) { count -> unreadMessageCount = count }
        }
    }

    // Manage data listeners
    DisposableEffect(Unit) {
        var nameMap = mapOf<String, String>()
        var deferralSnapshot: DataSnapshot? = null
        var namesLoaded = false
        var deferralsLoaded = false

        fun tryMerge() {
            if (!namesLoaded || !deferralsLoaded) return
            val snap = deferralSnapshot ?: return
            val items = mutableListOf<DeferralRequest>()
            for (child in snap.children) {
                val status = child.child("status").getValue(String::class.java) ?: ""
                val courseCode = child.child("courseCode").getValue(String::class.java) ?: ""
                val reason = child.child("reasonCategory").getValue(String::class.java) ?: ""
                val studentId = child.child("studentId").getValue(String::class.java) ?: ""
                val details = child.child("additionalDetails").getValue(String::class.java) ?: ""
                val examDate = child.child("examDate").getValue(String::class.java) ?: ""
                val studentName = child.child("studentName").getValue(String::class.java)?.takeIf { it.isNotBlank() }
                    ?: nameMap[studentId]
                    ?: studentId.take(10)
                items.add(DeferralRequest(
                    id = child.key ?: "",
                    studentId = studentId,
                    studentName = studentName,
                    courseCode = courseCode,
                    examType = "Exam",
                    examDate = examDate,
                    reasonCategory = reason,
                    additionalDetails = details,
                    status = status
                ))
            }
            deferrals = items
            isLoading = false
        }

        // Fetch user mapping for ID -> Name resolution
        val usersRef = Firebase.database.reference.child("users")
        val usersListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = mutableMapOf<String, String>()
                for (child in snapshot.children) {
                    val dbKey = child.key ?: ""
                    val first = child.child("first").getValue(String::class.java) ?: ""
                    val last = child.child("last").getValue(String::class.java) ?: ""
                    val username = child.child("username").getValue(String::class.java) ?: ""
                    map[dbKey] = if (first.isNotBlank() || last.isNotBlank()) "$first $last".trim() else username
                }
                nameMap = map
                namesLoaded = true
                tryMerge()
            }
            override fun onCancelled(error: DatabaseError) {
                namesLoaded = true
                tryMerge()
            }
        }
        usersRef.addListenerForSingleValueEvent(usersListener)

        // Listen for all deferral requests globally
        val deferralsRef = Firebase.database.reference.child("deferral_requests")
        val deferralsListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                deferralSnapshot = snapshot
                deferralsLoaded = true
                tryMerge()
            }
            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }
        deferralsRef.addValueEventListener(deferralsListener)

        onDispose {
            deferralsRef.removeEventListener(deferralsListener)
        }
    }

    AdminHomeScreenContent(
        deferrals = deferrals,
        isLoading = isLoading,
        modifier = modifier,
        onNavigateToSchedule = onNavigateToSchedule,
        onNavigateToMessages = onNavigateToMessages,
        onNavigateToRoles = onNavigateToRoles,
        onLogout = { authViewModel?.logout() },
        onSwitchAccount = onSwitchAccount,
        onNavigateToAiAnalytics = onNavigateToAiAnalytics,
        unreadMessageCount = unreadMessageCount
    )
}

/**
 * Stateless content of the Admin Home Screen.
 *
 * Handles the rendering of stats cards, charts, and navigation buttons.
 *
 * @param deferrals The list of [DeferralRequest]s to analyze and display.
 * @param isLoading Whether data is currently being fetched.
 * @param onLogout Triggers user logout.
 */
@Composable
fun AdminHomeScreenContent(
    deferrals: List<DeferralRequest>,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    onNavigateToSchedule: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
    onNavigateToRoles: () -> Unit = {},
    onLogout: () -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    onNavigateToAiAnalytics: () -> Unit = {},
    unreadMessageCount: Int = 0
) {
    val s = rememberScale()
    val totalDeferrals = deferrals.size
    val approved = deferrals.count { it.status.equals("Approved", ignoreCase = true) }
    val pending = deferrals.count { it.status.equals("Pending", ignoreCase = true) }
    val denied = deferrals.count { it.status.equals("Denied", ignoreCase = true) || it.status.equals("Rejected", ignoreCase = true) }

    val perCourse = deferrals.groupBy { it.courseCode }.mapValues { it.value.size }
    val perReason = deferrals.groupBy { it.reasonCategory }.mapValues { it.value.size }
    val perStudent = deferrals.groupBy { it.studentName }.mapValues { it.value.size }

    Scaffold(
        bottomBar = {
            AdminBottomNavBar(
                selectedTab = 0,
                onHomeClick = {},
                onScheduleClick = onNavigateToSchedule,
                onMessagesClick = onNavigateToMessages,
                unreadMessageCount = unreadMessageCount
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1FA1F4))
            }
        } else {
            LazyColumn(modifier = modifier.fillMaxSize().padding(innerPadding)) {
                item { AdminHeader(onLogout = onLogout, onSwitchAccount = onSwitchAccount) }

                item {
                    Spacer(modifier = Modifier.height(s.dp(20)))
                    Text(text = "Overview", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                    Spacer(modifier = Modifier.height(s.dp(12)))
                }

                item {
                    Spacer(modifier = Modifier.height(s.dp(16)))
                    Button(
                        onClick = onNavigateToRoles,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(48)),
                        shape = RoundedCornerShape(s.dp(12)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0))
                    ) {
                        Text(text = "👤 Manage User Roles", fontSize = s.sp(14), fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(modifier = Modifier.height(s.dp(12)))
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(s.dp(10)))
                    Button(
                        onClick = onNavigateToAiAnalytics,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(48)),
                        shape = RoundedCornerShape(s.dp(12)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107))
                    ) {
                        Text(text = "✨ AI Analytics", fontSize = s.sp(14), fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(s.dp(12)))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)),
                        horizontalArrangement = Arrangement.spacedBy(s.dp(10))
                    ) {
                        AdminStatCard("Total", totalDeferrals.toString(), Color(0xFF1FA1F4), Modifier.weight(1f))
                        AdminStatCard("Approved", approved.toString(), Color(0xFF4CAF50), Modifier.weight(1f))
                        AdminStatCard("Pending", pending.toString(), Color(0xFFFFC107), Modifier.weight(1f))
                        AdminStatCard("Denied", denied.toString(), Color(0xFFF44336), Modifier.weight(1f))
                    }
                }

                if (perCourse.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(24)))
                        Text(text = "Deferrals by Course", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                        Spacer(modifier = Modifier.height(s.dp(12)))
                        BarChartCard(data = perCourse)
                    }
                }

                if (perReason.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(24)))
                        Text(text = "Deferral Reasons", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                        Spacer(modifier = Modifier.height(s.dp(12)))
                        PieChartCard(data = perReason)
                    }
                }

                if (perStudent.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(24)))
                        Text(text = "Deferrals by Student", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                        Spacer(modifier = Modifier.height(s.dp(12)))
                        BarChartCard(data = perStudent)
                    }
                }

                if (perCourse.isEmpty() && perReason.isEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(s.dp(24)))
                        Box(modifier = Modifier.fillMaxWidth().height(s.dp(100)), contentAlignment = Alignment.Center) {
                            Text("No deferral data yet. Charts will appear when students submit requests.", color = Color.Gray, fontSize = s.sp(13), textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = s.dp(32)))
                        }
                    }
                }

                // Bottom padding so last item clears the nav bar
                item { Spacer(modifier = Modifier.height(s.dp(24))) }
            }
        }
    }
}

/** Header component for the Admin Dashboard. */
@Composable
fun AdminHeader(onLogout: () -> Unit = {}, onSwitchAccount: () -> Unit = {}) {
    val s = rememberScale()
    var expanded by remember { mutableStateOf(false) }
    val userInitials = rememberUserInitials()

    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E1E)).padding(horizontal = s.dp(16), vertical = s.dp(20)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(text = "Admin Dashboard", color = Color.White, fontSize = s.sp(26), fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(text = "Deferral Analytics", color = Color.Gray, fontSize = s.sp(14))
        }
        Box {
            ProfileInitialsIcon(initials = userInitials, size = 40, onClick = { expanded = true })
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(Color(0xFF2C2C2C))) {
                DropdownMenuItem(text = { Text("Switch Account", color = Color.White) }, onClick = { expanded = false; onSwitchAccount() })
                DropdownMenuItem(text = { Text("Logout", color = Color(0xFFF44336)) }, onClick = { expanded = false; onLogout() })
            }
        }
    }
}

/** Card displaying a single numeric statistic. */
@Composable
fun AdminStatCard(title: String, count: String, color: Color, modifier: Modifier = Modifier) {
    val s = rememberScale()
    Column(
        modifier = modifier.clip(RoundedCornerShape(s.dp(12))).background(Color(0xFF1E1E1E)).padding(s.dp(12)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = count, color = color, fontSize = s.sp(28), fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(s.dp(4)))
        Text(text = title, color = Color.Gray, fontSize = s.sp(11), textAlign = TextAlign.Center)
    }
}

/** Displays a relative comparison of data using a vertical bar chart. */
@Composable
fun BarChartCard(data: Map<String, Int>) {
    val s = rememberScale()
    val maxValue = data.values.maxOrNull() ?: 1
    val colors = listOf(
        Color(0xFF1FA1F4), Color(0xFF4CAF50), Color(0xFFFFC107),
        Color(0xFFF44336), Color(0xFF9C27B0), Color(0xFFFF9800),
        Color(0xFF00BCD4), Color(0xFF8BC34A)
    )

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).clip(RoundedCornerShape(s.dp(16))).background(Color(0xFF1E1E1E)).padding(s.dp(16))
    ) {
        data.entries.forEachIndexed { index, entry ->
            val barColor = colors[index % colors.size]
            val barWidth = if (maxValue > 0) entry.value.toFloat() / maxValue.toFloat() else 0f
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = s.dp(6)), verticalAlignment = Alignment.CenterVertically) {
                Text(text = entry.key, color = Color.White, fontSize = s.sp(11), modifier = Modifier.width(s.dp(90)), maxLines = 1)
                Box(modifier = Modifier.weight(1f).height(s.dp(20)).clip(RoundedCornerShape(s.dp(4))).background(Color(0xFF2A2A2A))) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(barWidth).clip(RoundedCornerShape(s.dp(4))).background(barColor))
                }
                Text(text = entry.value.toString(), color = barColor, fontSize = s.sp(13), fontWeight = FontWeight.Bold, modifier = Modifier.width(s.dp(30)), textAlign = TextAlign.End)
            }
        }
    }
}

/** Displays data distribution using a circular pie chart. */
@Composable
fun PieChartCard(data: Map<String, Int>) {
    val s = rememberScale()
    val total = data.values.sum().toFloat()
    val colors = listOf(Color(0xFF1FA1F4), Color(0xFF4CAF50), Color(0xFFFFC107), Color(0xFFF44336), Color(0xFF9C27B0))

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).clip(RoundedCornerShape(s.dp(16))).background(Color(0xFF1E1E1E)).padding(s.dp(16))
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(s.dp(200)), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(s.dp(180))) {
                var startAngle = -90f
                data.entries.forEachIndexed { index, entry ->
                    val sweepAngle = if (total > 0) (entry.value.toFloat() / total) * 360f else 0f
                    drawArc(color = colors[index % colors.size], startAngle = startAngle, sweepAngle = sweepAngle, useCenter = true)
                    startAngle += sweepAngle
                }
            }
        }
        Spacer(modifier = Modifier.height(s.dp(16)))
        data.entries.forEachIndexed { index, entry ->
            val percentage = if (total > 0) (entry.value.toFloat() / total * 100).toInt() else 0
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = s.dp(4)), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(s.dp(12)).clip(CircleShape).background(colors[index % colors.size]))
                Spacer(modifier = Modifier.width(s.dp(8)))
                Text(text = entry.key, color = Color.White, fontSize = s.sp(13), modifier = Modifier.weight(1f))
                Text(text = "${entry.value} ($percentage%)", color = Color.Gray, fontSize = s.sp(12))
            }
        }
    }
}

/** Bottom navigation bar tailored for Administrators. */
@Composable
fun AdminBottomNavBar(
    selectedTab: Int = 0,
    onHomeClick: () -> Unit = {},
    onScheduleClick: () -> Unit = {},
    onMessagesClick: () -> Unit = {},
    unreadMessageCount: Int = 0
) {
    val s = rememberScale()
    NavigationBar(containerColor = Color(0xFF1E1E1E), tonalElevation = 0.dp) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = onHomeClick,
            icon = {
                Box(
                    modifier = Modifier.size(if (selectedTab == 0) s.dp(40) else s.dp(24)).clip(CircleShape).background(if (selectedTab == 0) Color(0xFF1FA1F4) else Color.Transparent),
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
            onClick = onScheduleClick,
            icon = {
                Box(
                    modifier = Modifier.size(if (selectedTab == 1) s.dp(40) else s.dp(24)).clip(CircleShape).background(if (selectedTab == 1) Color(0xFF1FA1F4) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Filled.DateRange, contentDescription = "Schedule", tint = Color.White, modifier = Modifier.size(s.dp(24)))
                }
            },
            label = { Text("Schedule", color = Color.White, fontSize = s.sp(10)) },
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = onMessagesClick,
            icon = {
                BadgedBox(badge = {
                    if (unreadMessageCount > 0) {
                        Badge(containerColor = Color(0xFFF44336)) {
                            Text(
                                text = if (unreadMessageCount > 9) "9+" else unreadMessageCount.toString(),
                                color = Color.White, fontSize = s.sp(9), fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }) {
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
fun AdminHomeScreenPreview() {
    val s = rememberScale()
    AdminHomeScreen()
}