// AdminProctorAssignmentScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import com.google.firebase.functions.functions
import com.gforce.deferit.database.MessageDatabase

/**
 * Data model for a proctor available for assignment.
 *
 * @property id Unique ID of the proctor.
 * @property name Display name of the proctor.
 * @property availableDays List of short day strings (e.g., "M", "Tu") the proctor is available.
 * @property availableSlots Map of day strings to list of slot type integers (1: Morning, 2: Afternoon, 3: Evening).
 * @property availableTime Human-readable summary of overall availability.
 * @property assignedCount Number of shifts currently assigned to this proctor.
 */
data class AvailableProctor(
    val id: String,
    val name: String,
    val availableDays: List<String>,
    val availableSlots: Map<String, List<Int>> = emptyMap(),
    val availableTime: String,
    val assignedCount: Int = 0
)

/**
 * Represents a single deferral exam session requiring a proctor.
 *
 * @property id Unique ID of the session/slot.
 * @property course Display title (e.g., "Room 7-202").
 * @property examType Label for the slot time (e.g., "Morning").
 * @property room Physical room identifier.
 * @property date Date string (MM/dd/yyyy).
 * @property day Short day of the week (e.g., "M").
 * @property time Formatted time range.
 * @property capacity Seating capacity.
 * @property slotType Integer representation of the time slot.
 * @property assignedProctorId ID of the proctor assigned to this session, or null.
 * @property assignedProctorName Name of the assigned proctor, or null.
 */
data class ExamSession(
    val id: String,
    val course: String,
    val examType: String,
    val room: String,
    val date: String,
    val day: String,
    val time: String,
    val capacity: Int,
    val studentsRegistered: Int,
    val slotType: Int = 0,
    val assignedProctorId: String? = null,
    val assignedProctorName: String? = null
)

/**
 * Checks if a specific proctor's availability matches the requirements of an exam session.
 */
private fun isProctorAvailableForSession(proctor: AvailableProctor, session: ExamSession): Boolean {
    val dayOk = proctor.availableDays.contains(session.day)
    if (!dayOk) return false
    if (proctor.availableSlots.isEmpty()) return true
    val slotsForDay = proctor.availableSlots[session.day] ?: emptyList()
    if (slotsForDay.isEmpty()) return true
    return slotsForDay.contains(session.slotType)
}

/**
 * Returns a human-readable reason why a proctor cannot be assigned to a session.
 */
private fun getUnavailableReason(proctor: AvailableProctor?, session: ExamSession): String? {
    if (proctor == null) return null
    if (!proctor.availableDays.contains(session.day)) return "Not available on ${session.day}"
    if (proctor.availableSlots.isNotEmpty()) {
        val slotsForDay = proctor.availableSlots[session.day] ?: emptyList()
        if (slotsForDay.isNotEmpty() && !slotsForDay.contains(session.slotType)) {
            return "Not available for ${session.examType} slot"
        }
    }
    return null
}

/**
 * Admin screen for manually and automatically assigning proctors to deferral slots.
 *
 * This screen provides:
 * - Real-time statistics on assignment progress.
 * - A list of available proctors with their current load and availability.
 * - A list of all scheduled exam sessions.
 * - Manual assignment: Select a proctor, then tap a valid session.
 * - Auto-assignment: Distributes proctors evenly across unassigned sessions based on availability.
 * - Integration with Cloud Functions to verify user roles.
 *
 * @param onNavigateToHome Callback to return to the admin dashboard.
 * @param onNavigateToSettings Optional settings callback.
 * @param onNavigateToMessages Callback to open the messaging system.
 */
@Composable
fun AdminProctorAssignmentScreen(
    modifier: Modifier = Modifier,
    onNavigateToHome: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
) {
    val s = rememberScale()
    val currentUid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "" }

    var selectedProctor by remember { mutableStateOf<AvailableProctor?>(null) }
    var proctors by remember { mutableStateOf<List<AvailableProctor>>(emptyList()) }
    var sessions by remember { mutableStateOf<List<ExamSession>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isProctorsLoading by remember { mutableStateOf(true) }
    var proctorNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var unreadMessageCount by remember { mutableIntStateOf(0) }

    // Load badge count for messaging
    LaunchedEffect(currentUid) {
        if (currentUid.isNotEmpty()) {
            val messageDb = MessageDatabase()
            messageDb.getTotalUnreadCount(currentUid) { count ->
                unreadMessageCount = count
            }
        }
    }

    // Load proctors by verifying roles via Cloud Functions
    LaunchedEffect(Unit) {
        Firebase.database.reference.child("users")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val nameMap = mutableMapOf<String, String>()

                    data class UserInfo(
                        val uuid: String,
                        val displayName: String,
                        val email: String,
                        val availDays: List<String>,
                        val availSlots: Map<String, List<Int>> = emptyMap()
                    )

                    val allUsers = mutableListOf<UserInfo>()

                    val dayMap = mapOf(
                        "Monday" to "M", "Tuesday" to "Tu", "Wednesday" to "W",
                        "Thursday" to "Th", "Friday" to "F", "Saturday" to "Sa", "Sunday" to "Su"
                    )

                    for (child in snapshot.children) {
                        val uuid = child.child("uuid").getValue(String::class.java) ?: ""
                        val username = child.child("username").getValue(String::class.java) ?: ""
                        val first = child.child("first").getValue(String::class.java) ?: ""
                        val last = child.child("last").getValue(String::class.java) ?: ""
                        val email = child.child("email").getValue(String::class.java) ?: ""

                        if (uuid.isNotEmpty() && email.isNotEmpty()) {
                            val displayName = if (first.isNotBlank() || last.isNotBlank()) {
                                "$first $last".trim()
                            } else username
                            nameMap[uuid] = displayName

                            val availDays = mutableListOf<String>()
                            val availSlots = mutableMapOf<String, List<Int>>()
                            val slotsSnap = child.child("availability").child("slots")
                            for (daySnap in slotsSnap.children) {
                                val shortDay = dayMap[daySnap.key] ?: ""
                                if (shortDay.isNotEmpty()) {
                                    availDays.add(shortDay)
                                    val slotTypes = mutableListOf<Int>()
                                    for (timeSnap in daySnap.children) {
                                        val start = timeSnap.child("startTime").getValue(String::class.java) ?: ""
                                        val end = timeSnap.child("endTime").getValue(String::class.java) ?: ""
                                        val slotType = when {
                                            start.contains("9:00") && end.contains("12:00") -> 1
                                            start.contains("1:00") && end.contains("4:00") -> 2
                                            start.contains("5:00") && end.contains("8:00") -> 3
                                            else -> 0
                                        }
                                        if (slotType > 0) slotTypes.add(slotType)
                                    }
                                    availSlots[shortDay] = slotTypes
                                }
                            }

                            allUsers.add(UserInfo(uuid, displayName, email, availDays, availSlots))
                        }
                    }
                    proctorNames = nameMap

                    if (allUsers.isEmpty()) {
                        isProctorsLoading = false
                        return
                    }

                    val functions = Firebase.functions("us-central1")
                    val loadedProctors = mutableListOf<AvailableProctor>()
                    var checkedCount = 0

                    allUsers.forEach { userInfo ->
                        val data = hashMapOf("email" to userInfo.email)
                        functions.getHttpsCallable("getUserRole").call(data)
                            .addOnSuccessListener { result ->
                                val role = (result.data as? Map<*, *>)?.get("role") as? String
                                if (role.equals("Proctor", ignoreCase = true) || role.equals("Faculty", ignoreCase = true)) {
                                    synchronized(loadedProctors) {
                                        loadedProctors.add(
                                            AvailableProctor(
                                                id = userInfo.uuid,
                                                name = userInfo.displayName,
                                                availableDays = userInfo.availDays.ifEmpty { listOf("M", "Tu", "W", "Th", "F") },
                                                availableSlots = userInfo.availSlots,
                                                availableTime = "9:00 AM - 5:00 PM",
                                                assignedCount = 0
                                            )
                                        )
                                    }
                                }
                                checkedCount++
                                if (checkedCount == allUsers.size) {
                                    proctors = loadedProctors.toList()
                                    isProctorsLoading = false
                                }
                            }
                            .addOnFailureListener {
                                checkedCount++
                                if (checkedCount == allUsers.size) {
                                    proctors = loadedProctors.toList()
                                    isProctorsLoading = false
                                }
                            }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    isProctorsLoading = false
                }
            })
    }

    // Load deferral sessions
    LaunchedEffect(Unit) {
        Firebase.database.reference.child("deferral_slots")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val loadedSessions = mutableListOf<ExamSession>()

                    for (child in snapshot.children) {
                        val slotId = child.key ?: ""
                        val date = child.child("date").getValue(String::class.java) ?: ""
                        val startTime = child.child("startTime").getValue(String::class.java) ?: ""
                        val endTime = child.child("endTime").getValue(String::class.java) ?: ""
                        val roomId = child.child("roomID").getValue(String::class.java) ?: ""
                        val capacity = child.child("capacity").getValue(Int::class.java) ?: 0
                        val proctorId = child.child("proctorId").getValue(String::class.java) ?: ""
                        val slotType = child.child("slotType").getValue(Int::class.java) ?: 0

                        val dayOfWeek = try {
                            val sdf = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)
                            val parsed = sdf.parse(date)
                            if (parsed != null) {
                                val cal = java.util.Calendar.getInstance()
                                cal.time = parsed
                                when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
                                    java.util.Calendar.SUNDAY -> "Su"
                                    java.util.Calendar.MONDAY -> "M"
                                    java.util.Calendar.TUESDAY -> "Tu"
                                    java.util.Calendar.WEDNESDAY -> "W"
                                    java.util.Calendar.THURSDAY -> "Th"
                                    java.util.Calendar.FRIDAY -> "F"
                                    java.util.Calendar.SATURDAY -> "Sa"
                                    else -> ""
                                }
                            } else ""
                        } catch (e: Exception) { "" }

                        val slotLabel = when (slotType) {
                            1 -> "Morning"
                            2 -> "Afternoon"
                            3 -> "Evening"
                            else -> "Session"
                        }

                        val assignedName = if (proctorId.isNotEmpty()) {
                            proctorNames[proctorId] ?: proctorId.take(8)
                        } else null

                        loadedSessions.add(
                            ExamSession(
                                id = slotId,
                                course = "Room $roomId",
                                examType = slotLabel,
                                room = roomId,
                                date = date,
                                day = dayOfWeek,
                                time = "$startTime - $endTime",
                                capacity = capacity,
                                studentsRegistered = 0,
                                slotType = slotType,
                                assignedProctorId = proctorId.ifEmpty { null },
                                assignedProctorName = assignedName
                            )
                        )
                    }

                    sessions = loadedSessions.sortedBy { it.date }
                    isLoading = false
                }

                override fun onCancelled(error: DatabaseError) {
                    isLoading = false
                }
            })
    }

    val proctorsWithCounts = remember(proctors, sessions) {
        proctors.map { proctor ->
            val count = sessions.count { it.assignedProctorId == proctor.id }
            proctor.copy(assignedCount = count)
        }
    }

    val sessionsWithNames = remember(sessions, proctorNames) {
        sessions.map { session ->
            if (session.assignedProctorId != null) {
                session.copy(assignedProctorName = proctorNames[session.assignedProctorId] ?: session.assignedProctorName)
            } else session
        }
    }

    val unassignedCount = sessionsWithNames.count { it.assignedProctorId == null }
    val assignedCount = sessionsWithNames.count { it.assignedProctorId != null }

    Scaffold(
        bottomBar = {
            AdminBottomNavBar(
                selectedTab = 1,
                onHomeClick = onNavigateToHome,
                onScheduleClick = {},
                onMessagesClick = onNavigateToMessages,
                unreadMessageCount = unreadMessageCount
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF1FA1F4))
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E1E1E))
                            .padding(s.dp(16))
                    ) {
                        Text(text = "Proctor Assignment", color = Color.White, fontSize = s.sp(24), fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(s.dp(4)))
                        Text(text = "Select a proctor, then tap a session to assign", color = Color.Gray, fontSize = s.sp(13))
                        Spacer(modifier = Modifier.height(s.dp(12)))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(s.dp(10))
                        ) {
                            AssignmentStatChip(label = "Assigned", count = assignedCount, color = Color(0xFF4CAF50), modifier = Modifier.weight(1f))
                            AssignmentStatChip(label = "Unassigned", count = unassignedCount, color = Color(0xFFFFC107), modifier = Modifier.weight(1f))
                            AssignmentStatChip(label = "Proctors", count = proctorsWithCounts.size, color = Color(0xFF1FA1F4), modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(s.dp(16)))
                    Button(
                        onClick = {
                            val result = autoAssignProctors(sessionsWithNames, proctorsWithCounts)
                            result.first.forEach { session ->
                                if (session.assignedProctorId != null) {
                                    Firebase.database.reference
                                        .child("deferral_slots")
                                        .child(session.id)
                                        .child("proctorId")
                                        .setValue(session.assignedProctorId)
                                }
                            }
                            selectedProctor = null
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)).height(s.dp(44)),
                        shape = RoundedCornerShape(s.dp(12)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Text(text = "⚡ Auto-Assign Evenly", fontSize = s.sp(14), fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(s.dp(4)))
                    Text(
                        text = "System automatically auto-assigns proctors every Sunday at 9:00 PM",
                        color = Color.Gray,
                        fontSize = s.sp(10),
                        modifier = Modifier.padding(horizontal = s.dp(20))
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(s.dp(20)))
                    Text(text = "Available Proctors", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                    Spacer(modifier = Modifier.height(s.dp(4)))
                    Text(
                        text = if (selectedProctor != null) "Selected: ${selectedProctor!!.name} — tap a session below" else "Tap a proctor to select",
                        color = if (selectedProctor != null) Color(0xFF1FA1F4) else Color.Gray,
                        fontSize = s.sp(12),
                        modifier = Modifier.padding(horizontal = s.dp(16))
                    )
                    Spacer(modifier = Modifier.height(s.dp(12)))
                }

                item {
                    if (isProctorsLoading) {
                        Box(modifier = Modifier.fillMaxWidth().height(s.dp(80)), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color(0xFF1FA1F4), modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    } else if (proctorsWithCounts.isEmpty()) {
                        Text(
                            text = "No proctors found. Assign the 'Proctor' or 'Faculty' role to users first.",
                            color = Color.Gray,
                            fontSize = s.sp(12),
                            modifier = Modifier.padding(horizontal = s.dp(16))
                        )
                    } else {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = s.dp(16)),
                            horizontalArrangement = Arrangement.spacedBy(s.dp(10))
                        ) {
                            items(proctorsWithCounts) { proctor ->
                                ProctorChip(
                                    proctor = proctor,
                                    isSelected = selectedProctor?.id == proctor.id,
                                    onClick = {
                                        selectedProctor = if (selectedProctor?.id == proctor.id) null else proctor
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(s.dp(20)))
                    Text(text = "Exam Sessions", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = s.dp(16)))
                    Spacer(modifier = Modifier.height(s.dp(12)))
                }

                if (sessionsWithNames.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(s.dp(100)), contentAlignment = Alignment.Center) {
                            Text("No deferral slots found.", color = Color.Gray, fontSize = s.sp(14))
                        }
                    }
                } else {
                    items(sessionsWithNames) { session ->
                        SessionAssignmentCard(
                            session = session,
                            selectedProctor = selectedProctor,
                            onAssign = { proctor ->
                                if (isProctorAvailableForSession(proctor, session)) {
                                    Firebase.database.reference
                                        .child("deferral_slots")
                                        .child(session.id)
                                        .child("proctorId")
                                        .setValue(proctor.id)
                                    selectedProctor = null
                                }
                            },
                            onUnassign = {
                                Firebase.database.reference
                                    .child("deferral_slots")
                                    .child(session.id)
                                    .child("proctorId")
                                    .setValue("")
                            }
                        )
                        Spacer(modifier = Modifier.height(s.dp(8)))
                    }
                }

                item { Spacer(modifier = Modifier.height(s.dp(20))) }
            }
        }
    }
}

/**
 * Business logic for distributing unassigned exam sessions to available proctors.
 *
 * It prioritizes proctors with the lowest current workload (assignedCount) who
 * are available for the session's specific day and time slot.
 */
fun autoAssignProctors(
    sessions: List<ExamSession>,
    proctors: List<AvailableProctor>
): Pair<List<ExamSession>, List<AvailableProctor>> {
    val mutableSessions = sessions.toMutableList()
    val proctorCounts = proctors.associate { it.id to it.assignedCount }.toMutableMap()

    mutableSessions.forEachIndexed { index, session ->
        if (session.assignedProctorId == null) {
            val available = proctors
                .filter { proctor -> isProctorAvailableForSession(proctor, session) }
                .sortedBy { proctorCounts[it.id] ?: 0 }

            if (available.isNotEmpty()) {
                val chosen = available.first()
                mutableSessions[index] = session.copy(
                    assignedProctorId = chosen.id,
                    assignedProctorName = chosen.name
                )
                proctorCounts[chosen.id] = (proctorCounts[chosen.id] ?: 0) + 1
            }
        }
    }

    val updatedProctors = proctors.map { proctor ->
        proctor.copy(assignedCount = proctorCounts[proctor.id] ?: 0)
    }

    return Pair(mutableSessions.toList(), updatedProctors)
}

/** Statistics chip showing counts for assigned/unassigned sessions. */
@Composable
fun AssignmentStatChip(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    val s = rememberScale()
    Column(
        modifier = modifier.clip(RoundedCornerShape(s.dp(10))).background(color.copy(alpha = 0.15f)).padding(s.dp(10)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = count.toString(), color = color, fontSize = s.sp(20), fontWeight = FontWeight.Bold)
        Text(text = label, color = color, fontSize = s.sp(10))
    }
}

/** Chip representing a proctor, showing their workload and a summary of available days. */
@Composable
fun ProctorChip(proctor: AvailableProctor, isSelected: Boolean, onClick: () -> Unit) {
    val s = rememberScale()
    Column(
        modifier = Modifier
            .width(s.dp(120))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(if (isSelected) Color(0xFF1FA1F4).copy(alpha = 0.2f) else Color(0xFF1E1E1E))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color(0xFF1FA1F4) else Color(0xFF2A2A2A),
                shape = RoundedCornerShape(s.dp(12))
            )
            .clickable { onClick() }
            .padding(s.dp(12)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(s.dp(40))
                .clip(CircleShape)
                .background(if (isSelected) Color(0xFF1FA1F4).copy(alpha = 0.3f) else Color(0xFF2A2A2A)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = if (isSelected) Color(0xFF1FA1F4) else Color.White,
                modifier = Modifier.size(s.dp(24))
            )
        }
        Spacer(modifier = Modifier.height(s.dp(6)))
        Text(
            text = proctor.name.split(" ").first(),
            color = if (isSelected) Color(0xFF1FA1F4) else Color.White,
            fontSize = s.sp(12),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(text = "${proctor.assignedCount} assigned", color = Color.Gray, fontSize = s.sp(9), textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(s.dp(4)))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            proctor.availableDays.take(4).forEach { day ->
                Box(
                    modifier = Modifier.size(s.dp(16)).clip(CircleShape).background(Color(0xFF1FA1F4).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = day.first().toString(), color = Color(0xFF1FA1F4), fontSize = s.sp(7), fontWeight = FontWeight.Bold)
                }
            }
            if (proctor.availableDays.size > 4) {
                Text(text = "+${proctor.availableDays.size - 4}", color = Color.Gray, fontSize = s.sp(7))
            }
        }
    }
}

/** Card representing a single exam session and its proctor assignment status. */
@Composable
fun SessionAssignmentCard(
    session: ExamSession,
    selectedProctor: AvailableProctor?,
    onAssign: (AvailableProctor) -> Unit,
    onUnassign: () -> Unit
) {
    val s = rememberScale()
    val isAssigned = session.assignedProctorId != null
    val canAssign = selectedProctor != null && !isAssigned && isProctorAvailableForSession(selectedProctor, session)
    val cantAssignReason = if (selectedProctor != null && !isAssigned) getUnavailableReason(selectedProctor, session) else null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = s.dp(16))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(
                when {
                    canAssign -> Color(0xFF1FA1F4).copy(alpha = 0.1f)
                    cantAssignReason != null -> Color(0xFFF44336).copy(alpha = 0.05f)
                    else -> Color(0xFF1E1E1E)
                }
            )
            .border(
                width = if (canAssign) 2.dp else 0.dp,
                color = if (canAssign) Color(0xFF1FA1F4).copy(alpha = 0.5f) else Color.Transparent,
                shape = RoundedCornerShape(s.dp(12))
            )
            .clickable(enabled = canAssign) { selectedProctor?.let { onAssign(it) } }
            .padding(s.dp(14))
    ) {
        Box(
            modifier = Modifier
                .width(s.dp(4))
                .height(s.dp(70))
                .clip(RoundedCornerShape(2.dp))
                .background(if (isAssigned) Color(0xFF4CAF50) else Color(0xFFFFC107))
        )
        Spacer(modifier = Modifier.width(s.dp(12)))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "${session.course} — ${session.examType}", color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(text = "${session.date} (${session.day}) • ${session.time}", color = Color.Gray, fontSize = s.sp(11))
            Text(text = "Room ${session.room} • Capacity: ${session.capacity}", color = Color.Gray, fontSize = s.sp(11))
            Spacer(modifier = Modifier.height(s.dp(6)))

            if (isAssigned) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(s.dp(8)))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.15f))
                            .padding(horizontal = s.dp(8), vertical = s.dp(3))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.Person, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(s.dp(12)))
                            Spacer(modifier = Modifier.width(s.dp(4)))
                            Text(text = session.assignedProctorName ?: "", color = Color(0xFF4CAF50), fontSize = s.sp(11), fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Unassign",
                        tint = Color.Gray,
                        modifier = Modifier.size(s.dp(18)).clickable { onUnassign() }
                    )
                }
            } else if (canAssign) {
                Text(text = "Tap to assign ${selectedProctor?.name}", color = Color(0xFF1FA1F4), fontSize = s.sp(11), fontWeight = FontWeight.Bold)
            } else if (cantAssignReason != null) {
                Text(text = cantAssignReason, color = Color(0xFFF44336).copy(alpha = 0.7f), fontSize = s.sp(11))
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(s.dp(8)))
                        .background(Color(0xFFFFC107).copy(alpha = 0.15f))
                        .padding(horizontal = s.dp(8), vertical = s.dp(3))
                ) {
                    Text(text = "Unassigned", color = Color(0xFFFFC107), fontSize = s.sp(11), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun AdminProctorAssignmentScreenPreview() {
    val s = rememberScale()
    AdminProctorAssignmentScreen()
}