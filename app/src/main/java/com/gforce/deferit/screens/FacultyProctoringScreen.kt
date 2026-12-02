// FacultyProctoringScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import com.gforce.deferit.database.MessageDatabase
import java.text.SimpleDateFormat
import java.util.*

/**
 * Screen for faculty members to manage their proctoring duties.
 * 
 * This screen provides navigation to various proctoring-related tasks such as:
 * - Setting availability for proctoring sessions.
 * - Viewing the current proctoring schedule.
 * - Starting or resuming an active proctoring session if one is currently scheduled.
 * - Reviewing and managing student deferral requests.
 * 
 * @param onNavigateToHome Callback to navigate back to the main home screen.
 * @param onNavigateToMessages Callback to navigate to the messaging screen.
 * @param onSetAvailability Callback to navigate to the availability setting screen.
 * @param onViewSchedule Callback to navigate to the schedule viewing screen.
 * @param onActiveSession Callback to navigate to an active proctoring session, passing the session ID.
 * @param onReviewDeferrals Callback to navigate to the deferral review screen.
 */
@Composable
fun FacultyProctoringScreen(
    modifier: Modifier = Modifier,
    onNavigateToHome: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
    onSetAvailability: () -> Unit = {},
    onViewSchedule: () -> Unit = {},
    onActiveSession: (String) -> Unit = {},
    onReviewDeferrals: () -> Unit = {}
) {
    val s = rememberScale()
    val currentUid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "" }

    var activeSlotId by remember { mutableStateOf<String?>(null) }
    var activeSlotRoom by remember { mutableStateOf("") }
    var isCheckingSession by remember { mutableStateOf(true) }
    var unreadMessageCount by remember { mutableIntStateOf(0) }

    // Load unread message count
    LaunchedEffect(currentUid) {
        if (currentUid.isNotEmpty()) {
            val messageDb = MessageDatabase()
            messageDb.getTotalUnreadCount(currentUid) { count ->
                unreadMessageCount = count
            }
        }
    }

    // Check for current active session
    LaunchedEffect(currentUid) {
        if (currentUid.isEmpty()) {
            isCheckingSession = false
            return@LaunchedEffect
        }

        val todaySdf = SimpleDateFormat("MM/dd/yyyy", Locale.US)
        val todayStr = todaySdf.format(Date())

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val currentSlotType = when (hour) {
            in 8..12 -> 1
            in 12..16 -> 2
            in 16..20 -> 3
            else -> 0
        }

        Firebase.database.reference.child("deferral_slots")
            .orderByChild("proctorId").equalTo(currentUid)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (child in snapshot.children) {
                        val date = child.child("date").getValue(String::class.java) ?: ""
                        val slotType = child.child("slotType").getValue(Int::class.java) ?: 0
                        val roomId = child.child("roomID").getValue(String::class.java) ?: ""

                        if (date == todayStr && (currentSlotType == 0 || slotType == currentSlotType)) {
                            activeSlotId = child.key
                            activeSlotRoom = roomId
                            break
                        }
                    }
                    isCheckingSession = false
                }

                override fun onCancelled(error: DatabaseError) {
                    isCheckingSession = false
                }
            })
    }

    val hasActiveSession = activeSlotId != null

    Scaffold(
        bottomBar = {
            FacultyBottomNavBar(
                selectedTab = 1,
                onHomeClick = onNavigateToHome,
                onProctoringClick = {},
                onMessagesClick = onNavigateToMessages,
                unreadMessageCount = unreadMessageCount
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = s.dp(24))
        ) {
            Spacer(modifier = Modifier.height(s.dp(24)))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNavigateToHome) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = "Back to Home",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(8)))
                Column {
                    Text(text = "Proctoring", color = Color.White, fontSize = s.sp(26), fontWeight = FontWeight.Bold)
                    Text(text = "Manage your proctoring duties", color = Color.Gray, fontSize = s.sp(13))
                }
            }

            Spacer(modifier = Modifier.weight(0.3f))

            ProctorActionCard(
                title = "Set Availability",
                description = "Set the days and times you're available to proctor exams",
                icon = Icons.Outlined.EditCalendar,
                color = Color(0xFF4CAF50),
                onClick = onSetAvailability
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            ProctorActionCard(
                title = "View Schedule",
                description = "See your upcoming proctoring sessions and assigned rooms",
                icon = Icons.Outlined.Schedule,
                color = Color(0xFF1FA1F4),
                onClick = onViewSchedule
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            if (isCheckingSession) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s.dp(16)))
                        .background(Color(0xFF1E1E1E))
                        .padding(s.dp(24)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(64))
                            .clip(CircleShape)
                            .background(Color.Gray.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.Gray, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                    Spacer(modifier = Modifier.width(s.dp(16)))
                    Text(text = "Checking for active session...", color = Color.Gray, fontSize = s.sp(14))
                }
            } else if (hasActiveSession) {
                ProctorActionCard(
                    title = "Active Session",
                    description = "You have a session right now — Room $activeSlotRoom. Tap to manage attendance and timers.",
                    icon = Icons.Filled.PlayArrow,
                    color = Color(0xFFF44336),
                    onClick = { onActiveSession(activeSlotId!!) }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s.dp(16)))
                        .background(Color(0xFF1E1E1E).copy(alpha = 0.5f))
                        .padding(s.dp(24)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(64))
                            .clip(CircleShape)
                            .background(Color.Gray.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Active Session",
                            tint = Color.Gray.copy(alpha = 0.5f),
                            modifier = Modifier.size(s.dp(32))
                        )
                    }
                    Spacer(modifier = Modifier.width(s.dp(16)))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Active Session", color = Color.Gray, fontSize = s.sp(17), fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "No active session right now. Sessions appear here when you have a scheduled slot at the current time.",
                            color = Color.Gray.copy(alpha = 0.6f),
                            fontSize = s.sp(12),
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(16)))

            ProctorActionCard(
                title = "Review Deferrals",
                description = "Review and approve or deny student deferral requests",
                icon = Icons.Outlined.RateReview,
                color = Color(0xFF9C27B0),
                onClick = onReviewDeferrals
            )

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * A reusable card component for proctoring-related actions.
 * 
 * @param title The main title of the action card.
 * @param description A brief description of the action.
 * @param icon The icon representing the action.
 * @param color The color associated with the action (applied to the icon background).
 * @param onClick Callback triggered when the card is clicked.
 */
@Composable
fun ProctorActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    val s = rememberScale()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(s.dp(16)))
            .background(Color(0xFF1E1E1E))
            .clickable { onClick() }
            .padding(s.dp(24)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(s.dp(64))
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = color, modifier = Modifier.size(s.dp(32)))
        }
        Spacer(modifier = Modifier.width(s.dp(16)))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = s.sp(17), fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = description, color = Color.Gray, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun FacultyProctoringScreenPreview() {
    val s = rememberScale()
    FacultyProctoringScreen()
}