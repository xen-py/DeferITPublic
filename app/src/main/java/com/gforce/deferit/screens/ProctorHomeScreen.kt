// ProctorHomeScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

/**
 * Represents a single proctoring shift assigned to a proctor.
 * 
 * @property slotId The unique ID of the deferral slot.
 * @property date The date of the shift (MM/dd/yyyy).
 * @property startTime Formatted start time.
 * @property endTime Formatted end time.
 * @property roomId The ID of the assigned exam room.
 * @property capacity Seating capacity of the room.
 * @property slotType Integer representation of the time slot (1: Morning, 2: Afternoon, 3: Evening).
 */
data class ProctorShift(
    val slotId: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val roomId: String,
    val capacity: Int,
    val slotType: Int
)

/**
 * Represents a request to swap a proctoring shift with another proctor.
 * 
 * @property id Unique ID of the swap request.
 * @property slotId ID of the shift to be swapped.
 * @property slotType Type of the shift.
 * @property requesterId ID of the proctor posting the request.
 * @property requesterName Name of the proctor posting the request.
 * @property status Current state of the request ("OPEN", "CLAIMED", "CANCELLED").
 * @property claimedBy ID of the proctor who claimed the shift.
 * @property claimedByName Name of the proctor who claimed the shift.
 */
data class SwapRequest(
    val id: String = "",
    val slotId: String = "",
    val slotType: Int = 0,
    val requesterId: String = "",
    val requesterName: String = "",
    val date: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val roomId: String = "",
    val status: String = "OPEN",
    val claimedBy: String = "",
    val claimedByName: String = "",
    val timestamp: Long = 0L
)

/**
 * The primary dashboard for Proctor users.
 * 
 * This screen manages the proctor's schedule and shift-swapping functionality.
 * Features:
 * - View assigned proctoring shifts ("My Shifts").
 * - Initiate a swap request for an assigned shift.
 * - View and claim open swap requests from other proctors.
 * - Conflict checking: Warns if a swap request is outside the current proctor's set availability.
 * - Navigation to live exam sessions.
 * 
 * @param onBack Callback to return to the previous screen.
 * @param onNavigateToAvailability Callback to set proctor availability.
 * @param onNavigateToSchedule Callback to view the full schedule.
 * @param onNavigateToMessages Callback to open the messaging interface.
 * @param onActiveSession Callback to enter a live proctoring session for a specific slot.
 */
@Composable
fun ProctorHomeScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigateToAvailability: () -> Unit = {},
    onNavigateToSchedule: () -> Unit = {},
    onNavigateToMessages: () -> Unit = {},
    onActiveSession: (String) -> Unit = {}
) {
    val s = rememberScale()
    val isInspection = LocalInspectionMode.current
    val currentUserId = if (isInspection) "preview_user" else FirebaseAuth.getInstance().currentUser?.uid ?: ""
    var currentUsername by remember { mutableStateOf(if (isInspection) "Preview Proctor" else "") }
    var selectedTab by remember { mutableIntStateOf(0) }

    // My Shifts state
    var myShifts by remember { mutableStateOf(
        if (isInspection) listOf(
            ProctorShift("1", "2024-05-20", "09:00", "12:00", "A101", 30, 1),
            ProctorShift("2", "2024-05-21", "13:00", "16:00", "B202", 25, 2)
        ) else emptyList()
    ) }
    var isShiftsLoading by remember { mutableStateOf(!isInspection) }

    // Swap Requests state
    var swapRequests by remember { mutableStateOf(
        if (isInspection) listOf(
            SwapRequest("req1", "slot1", 1, "other_user", "John Doe", "2024-05-22", "10:00", "13:00", "C303", "OPEN", "", "", System.currentTimeMillis())
        ) else emptyList()
    ) }
    var isSwapsLoading by remember { mutableStateOf(!isInspection) }

    // Current proctor's availability
    var myAvailDays by remember { mutableStateOf<List<String>>(emptyList()) }
    var myAvailSlots by remember { mutableStateOf<Map<String, List<Int>>>(emptyMap()) }

    // Swap dialog state
    var shiftToSwap by remember { mutableStateOf<ProctorShift?>(null) }
    var showSwapConfirmDialog by remember { mutableStateOf(false) }

    // Claim dialog state
    var requestToClaim by remember { mutableStateOf<SwapRequest?>(null) }
    var showClaimConfirmDialog by remember { mutableStateOf(false) }
    var claimIsOutsideAvailability by remember { mutableStateOf(false) }

    // Fetch current user's profile and availability for conflict checks
    LaunchedEffect(currentUserId) {
        if (isInspection) return@LaunchedEffect
        if (currentUserId.isNotEmpty()) {
            Firebase.database.reference.child("users")
                .orderByChild("uuid").equalTo(currentUserId)
                .addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val dayMap = mapOf(
                            "Monday" to "M", "Tuesday" to "Tu", "Wednesday" to "W",
                            "Thursday" to "Th", "Friday" to "F", "Saturday" to "Sa", "Sunday" to "Su"
                        )
                        for (child in snapshot.children) {
                            currentUsername = child.child("username").getValue(String::class.java) ?: ""

                            val days = mutableListOf<String>()
                            val slots = mutableMapOf<String, List<Int>>()
                            val slotsSnap = child.child("availability").child("slots")
                            for (daySnap in slotsSnap.children) {
                                val shortDay = dayMap[daySnap.key] ?: ""
                                if (shortDay.isNotEmpty()) {
                                    days.add(shortDay)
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
                                    slots[shortDay] = slotTypes
                                }
                            }
                            myAvailDays = days
                            myAvailSlots = slots
                            break
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                })
        }
    }

    // Load shifts assigned to this proctor
    LaunchedEffect(currentUserId) {
        if (isInspection) return@LaunchedEffect
        if (currentUserId.isNotEmpty()) {
            Firebase.database.reference.child("deferral_slots")
                .orderByChild("proctorId").equalTo(currentUserId)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val shifts = mutableListOf<ProctorShift>()
                        for (child in snapshot.children) {
                            val slotId = child.child("id").getValue(String::class.java) ?: child.key ?: ""
                            val date = child.child("date").getValue(String::class.java) ?: ""
                            val startTime = child.child("startTime").getValue(String::class.java) ?: ""
                            val endTime = child.child("endTime").getValue(String::class.java) ?: ""
                            val roomId = child.child("roomID").getValue(String::class.java) ?: ""
                            val capacity = child.child("capacity").getValue(Int::class.java) ?: 0
                            val slotType = child.child("slotType").getValue(Int::class.java) ?: 0

                            shifts.add(ProctorShift(slotId, date, startTime, endTime, roomId, capacity, slotType))
                        }
                        myShifts = shifts.sortedBy { it.date }
                        isShiftsLoading = false
                    }
                    override fun onCancelled(error: DatabaseError) {
                        isShiftsLoading = false
                    }
                })
        } else {
            isShiftsLoading = false
        }
    }

    // Load all active swap requests
    LaunchedEffect(currentUserId) {
        if (isInspection) return@LaunchedEffect
        Firebase.database.reference.child("swap_requests")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val requests = mutableListOf<SwapRequest>()
                    for (child in snapshot.children) {
                        val request = SwapRequest(
                            id = child.key ?: "",
                            slotId = child.child("slotId").getValue(String::class.java) ?: "",
                            slotType = child.child("slotType").getValue(Int::class.java) ?: 0,
                            requesterId = child.child("requesterId").getValue(String::class.java) ?: "",
                            requesterName = child.child("requesterName").getValue(String::class.java) ?: "",
                            date = child.child("date").getValue(String::class.java) ?: "",
                            startTime = child.child("startTime").getValue(String::class.java) ?: "",
                            endTime = child.child("endTime").getValue(String::class.java) ?: "",
                            roomId = child.child("roomId").getValue(String::class.java) ?: "",
                            status = child.child("status").getValue(String::class.java) ?: "OPEN",
                            claimedBy = child.child("claimedBy").getValue(String::class.java) ?: "",
                            claimedByName = child.child("claimedByName").getValue(String::class.java) ?: "",
                            timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L
                        )
                        val isRelevant = (request.status == "OPEN")
                                || (request.status == "CLAIMED" && (request.requesterId == currentUserId || request.claimedBy == currentUserId))
                        if (isRelevant) {
                            requests.add(request)
                        }
                    }
                    swapRequests = requests.sortedByDescending { it.timestamp }
                    isSwapsLoading = false
                }
                override fun onCancelled(error: DatabaseError) {
                    isSwapsLoading = false
                }
            })
    }

    /**
     * Checks if the proctor is marked as available for the day and time of a swap request.
     */
    fun isAvailableForRequest(request: SwapRequest): Boolean {
        if (myAvailDays.isEmpty() && myAvailSlots.isEmpty()) return true

        val dayOfWeek = try {
            val sdf = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)
            val parsed = sdf.parse(request.date)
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

        if (!myAvailDays.contains(dayOfWeek)) return false

        if (myAvailSlots.isNotEmpty()) {
            val slotsForDay = myAvailSlots[dayOfWeek] ?: emptyList()
            if (slotsForDay.isNotEmpty() && request.slotType > 0 && !slotsForDay.contains(request.slotType)) {
                return false
            }
        }
        return true
    }

    if (showSwapConfirmDialog && shiftToSwap != null) {
        AlertDialog(
            onDismissRequest = { showSwapConfirmDialog = false },
            containerColor = Color(0xFF1E1E1E),
            title = { Text("Post Swap Request", color = Color.White) },
            text = {
                Text(
                    "Post this shift for another proctor to claim?\n\n" +
                            "Room: ${shiftToSwap!!.roomId}\n" +
                            "Date: ${shiftToSwap!!.date}\n" +
                            "Time: ${shiftToSwap!!.startTime} - ${shiftToSwap!!.endTime}",
                    color = Color.Gray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shift = shiftToSwap!!
                        val ref = Firebase.database.reference.child("swap_requests").push()
                        val data = mapOf(
                            "slotId" to shift.slotId,
                            "slotType" to shift.slotType,
                            "requesterId" to currentUserId,
                            "requesterName" to currentUsername,
                            "date" to shift.date,
                            "startTime" to shift.startTime,
                            "endTime" to shift.endTime,
                            "roomId" to shift.roomId,
                            "status" to "OPEN",
                            "claimedBy" to "",
                            "claimedByName" to "",
                            "timestamp" to ServerValue.TIMESTAMP
                        )
                        ref.setValue(data)
                        showSwapConfirmDialog = false
                        shiftToSwap = null
                        selectedTab = 1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA1F4))
                ) { Text("Post") }
            },
            dismissButton = {
                TextButton(onClick = { showSwapConfirmDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    if (showClaimConfirmDialog && requestToClaim != null) {
        AlertDialog(
            onDismissRequest = {
                showClaimConfirmDialog = false
                claimIsOutsideAvailability = false
            },
            containerColor = Color(0xFF1E1E1E),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (claimIsOutsideAvailability) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(s.dp(24))
                        )
                        Spacer(modifier = Modifier.width(s.dp(8)))
                    }
                    Text(
                        text = if (claimIsOutsideAvailability) "Outside Your Availability" else "Claim This Shift",
                        color = if (claimIsOutsideAvailability) Color(0xFFFFC107) else Color.White
                    )
                }
            },
            text = {
                Column {
                    if (claimIsOutsideAvailability) {
                        Text(
                            text = "This shift is outside your set availability. Are you sure you want to claim it anyway?",
                            color = Color(0xFFFFC107),
                            fontSize = s.sp(13)
                        )
                        Spacer(modifier = Modifier.height(s.dp(12)))
                    }
                    Text(
                        "Take over this shift from ${requestToClaim!!.requesterName}?\n\n" +
                                "Room: ${requestToClaim!!.roomId}\n" +
                                "Date: ${requestToClaim!!.date}\n" +
                                "Time: ${requestToClaim!!.startTime} - ${requestToClaim!!.endTime}",
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val req = requestToClaim!!
                        val updates = mapOf(
                            "status" to "CLAIMED",
                            "claimedBy" to currentUserId,
                            "claimedByName" to currentUsername
                        )
                        Firebase.database.reference.child("swap_requests").child(req.id)
                            .updateChildren(updates)
                        Firebase.database.reference.child("deferral_slots").child(req.slotId)
                            .child("proctorId").setValue(currentUserId)
                        showClaimConfirmDialog = false
                        claimIsOutsideAvailability = false
                        requestToClaim = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (claimIsOutsideAvailability) Color(0xFFFFC107) else Color(0xFF4CAF50)
                    )
                ) {
                    Text(
                        if (claimIsOutsideAvailability) "Claim Anyway" else "Claim",
                        color = if (claimIsOutsideAvailability) Color.Black else Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showClaimConfirmDialog = false
                    claimIsOutsideAvailability = false
                }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    Scaffold(
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ProctorHeader(onBack = onBack)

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
                            "My Shifts",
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
                                "Swap Requests",
                                color = if (selectedTab == 1) Color(0xFF1FA1F4) else Color.Gray,
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal
                            )
                            val openCount = swapRequests.count { it.status == "OPEN" && it.requesterId != currentUserId }
                            if (openCount > 0) {
                                Spacer(modifier = Modifier.width(s.dp(6)))
                                Box(
                                    modifier = Modifier
                                        .size(s.dp(20))
                                        .clip(CircleShape)
                                        .background(Color(0xFFF44336)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = openCount.toString(),
                                        color = Color.White,
                                        fontSize = s.sp(10),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                )
            }

            when (selectedTab) {
                0 -> MyShiftsTab(
                    shifts = myShifts,
                    isLoading = isShiftsLoading,
                    onRequestSwap = { shift ->
                        shiftToSwap = shift
                        showSwapConfirmDialog = true
                    },
                    onTapShift = { shift ->
                        onActiveSession(shift.slotId)
                    }
                )
                1 -> SwapRequestsTab(
                    requests = swapRequests,
                    currentUserId = currentUserId,
                    isLoading = isSwapsLoading,
                    onClaim = { request ->
                        requestToClaim = request
                        claimIsOutsideAvailability = !isAvailableForRequest(request)
                        showClaimConfirmDialog = true
                    },
                    onCancel = { request ->
                        Firebase.database.reference.child("swap_requests").child(request.id)
                            .child("status").setValue("CANCELLED")
                    }
                )
            }
        }
    }
}

/** Header component for the Proctor Home Screen. */
@Composable
fun ProctorHeader(onBack: () -> Unit = {}) {
    val s = rememberScale()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1E1E1E))
            .padding(horizontal = s.dp(8), vertical = s.dp(16)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }
        Spacer(modifier = Modifier.width(s.dp(4)))
        Text(
            text = "Proctor Schedule",
            color = Color.White,
            fontSize = s.sp(22),
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Content for the "My Shifts" tab.
 * 
 * Displays a grouped list of shifts assigned to the current proctor.
 */
@Composable
fun MyShiftsTab(
    shifts: List<ProctorShift>,
    isLoading: Boolean,
    onRequestSwap: (ProctorShift) -> Unit,
    onTapShift: (ProctorShift) -> Unit = {}
) {
    val s = rememberScale()
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF1FA1F4))
        }
    } else if (shifts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No shifts assigned", color = Color.Gray, fontSize = s.sp(16))
                Spacer(modifier = Modifier.height(s.dp(8)))
                Text("You'll see your shifts here once assigned.", color = Color.Gray, fontSize = s.sp(12))
            }
        }
    } else {
        val grouped = shifts.groupBy { it.date }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = s.dp(8))
        ) {
            grouped.forEach { (date, dateShifts) ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF2A2A2A))
                            .padding(horizontal = s.dp(16), vertical = s.dp(10))
                    ) {
                        Text(
                            text = date,
                            color = Color.White,
                            fontSize = s.sp(14),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(dateShifts) { shift ->
                    ShiftCard(shift = shift, onRequestSwap = { onRequestSwap(shift) }, onClick = { onTapShift(shift) })
                }
            }
        }
    }
}

/**
 * A card representing a single assigned shift.
 * 
 * Includes an option to request a swap for this shift.
 */
@Composable
fun ShiftCard(shift: ProctorShift, onRequestSwap: () -> Unit, onClick: () -> Unit = {}) {
    val s = rememberScale()
    val slotColor = when (shift.slotType) {
        1 -> Color(0xFF4CAF50)
        2 -> Color(0xFF2196F3)
        3 -> Color(0xFFFFC107)
        else -> Color(0xFF9E9E9E)
    }

    val slotLabel = when (shift.slotType) {
        1 -> "Morning"
        2 -> "Afternoon"
        3 -> "Evening"
        else -> "Shift"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = s.dp(16), vertical = s.dp(6))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(Color(0xFF1E1E1E))
            .clickable { onClick() }
            .padding(s.dp(14)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(s.dp(4))
                .height(s.dp(60))
                .clip(RoundedCornerShape(2.dp))
                .background(slotColor)
        )

        Spacer(modifier = Modifier.width(s.dp(12)))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Room ${shift.roomId}",
                color = Color.White,
                fontSize = s.sp(15),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(4)))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(s.dp(6)))
                    .background(slotColor.copy(alpha = 0.15f))
                    .padding(horizontal = s.dp(8), vertical = 2.dp)
            ) {
                Text(text = slotLabel, color = slotColor, fontSize = s.sp(10), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(s.dp(6)))
            Text(
                text = "${shift.startTime} - ${shift.endTime}",
                color = Color.Gray,
                fontSize = s.sp(12)
            )
            Text(
                text = "Capacity: ${shift.capacity}",
                color = Color.Gray,
                fontSize = s.sp(11)
            )
        }

        IconButton(
            onClick = onRequestSwap,
            modifier = Modifier
                .size(s.dp(40))
                .clip(CircleShape)
                .background(Color(0xFFFFC107).copy(alpha = 0.15f))
        ) {
            Icon(
                imageVector = Icons.Filled.SwapHoriz,
                contentDescription = "Request Swap",
                tint = Color(0xFFFFC107),
                modifier = Modifier.size(s.dp(22))
            )
        }
    }
}

/**
 * Content for the "Swap Requests" tab.
 * 
 * Displays available shifts posted by other proctors and the current user's own posts.
 */
@Composable
fun SwapRequestsTab(
    requests: List<SwapRequest>,
    currentUserId: String,
    isLoading: Boolean,
    onClaim: (SwapRequest) -> Unit,
    onCancel: (SwapRequest) -> Unit
) {
    val s = rememberScale()
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF1FA1F4))
        }
    } else if (requests.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No swap requests", color = Color.Gray, fontSize = s.sp(16))
                Spacer(modifier = Modifier.height(s.dp(8)))
                Text("Swap requests from other proctors will appear here.", color = Color.Gray, fontSize = s.sp(12))
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = s.dp(8))
        ) {
            // Only show OPEN posts under My Swap Posts
            val myRequests = requests.filter { it.requesterId == currentUserId && it.status == "OPEN" }
            if (myRequests.isNotEmpty()) {
                item {
                    Text(
                        text = "My Swap Posts",
                        color = Color(0xFF1FA1F4),
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = s.dp(16), vertical = s.dp(8))
                    )
                }
                items(myRequests) { request ->
                    SwapRequestCard(
                        request = request,
                        isOwn = true,
                        onAction = { onCancel(request) }
                    )
                }
            }

            val claimable = requests.filter { it.status == "OPEN" && it.requesterId != currentUserId }
            if (claimable.isNotEmpty()) {
                item {
                    Text(
                        text = "Available Shifts",
                        color = Color(0xFF4CAF50),
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = s.dp(16), vertical = s.dp(8))
                    )
                }
                items(claimable) { request ->
                    SwapRequestCard(
                        request = request,
                        isOwn = false,
                        onAction = { onClaim(request) }
                    )
                }
            }

            val completed = requests.filter {
                it.status == "CLAIMED" && (it.requesterId == currentUserId || it.claimedBy == currentUserId)
            }
            if (completed.isNotEmpty()) {
                item {
                    Text(
                        text = "Completed Swaps",
                        color = Color.Gray,
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = s.dp(16), vertical = s.dp(8))
                    )
                }
                items(completed) { request ->
                    SwapRequestCard(
                        request = request,
                        isOwn = request.requesterId == currentUserId,
                        onAction = {}
                    )
                }
            }


        }
    }
}

/**
 * Card representing a swap request post.
 * 
 * Shows details about the shift and provides an action button (Claim or Cancel).
 */
@Composable
fun SwapRequestCard(
    request: SwapRequest,
    isOwn: Boolean,
    onAction: () -> Unit
) {
    val s = rememberScale()
    val statusColor = when (request.status) {
        "OPEN" -> Color(0xFFFFC107)
        "CLAIMED" -> Color(0xFF4CAF50)
        "CANCELLED" -> Color(0xFFF44336)
        else -> Color.Gray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = s.dp(16), vertical = s.dp(4))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(Color(0xFF1E1E1E))
            .padding(s.dp(14)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(s.dp(4))
                .height(s.dp(60))
                .clip(RoundedCornerShape(2.dp))
                .background(statusColor)
        )

        Spacer(modifier = Modifier.width(s.dp(12)))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Room ${request.roomId}",
                    color = Color.White,
                    fontSize = s.sp(14),
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(s.dp(6)))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = s.dp(8), vertical = s.dp(4))
                    ) {
                        Text(text = request.status, color = statusColor, fontSize = s.sp(10), fontWeight = FontWeight.Bold)
                    }
                    if (request.status == "OPEN") {
                        if (isOwn) {
                            TextButton(
                                onClick = onAction,
                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF44336))
                            ) {
                                Text("Cancel", fontSize = s.sp(12), fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Spacer(modifier = Modifier.width(s.dp(8)))
                            Button(
                                onClick = onAction,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                shape = RoundedCornerShape(s.dp(8)),
                                contentPadding = PaddingValues(horizontal = s.dp(12), vertical = s.dp(4))
                            ) {
                                Text("Claim", fontSize = s.sp(12), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(4)))

            Text(
                text = if (isOwn) "Posted by you" else "Posted by ${request.requesterName}",
                color = Color.Gray,
                fontSize = s.sp(12)
            )
            Text(
                text = "${request.date} • ${request.startTime} - ${request.endTime}",
                color = Color.Gray,
                fontSize = s.sp(12)
            )

            if (request.status == "CLAIMED") {
                Spacer(modifier = Modifier.height(s.dp(4)))
                Text(
                    text = if (isOwn) "Claimed by ${request.claimedByName}" else "You claimed this shift",
                    color = Color(0xFF4CAF50),
                    fontSize = s.sp(11),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ProctorHomeScreenPreview() {
    val s = rememberScale()
    ProctorHomeScreen()
}