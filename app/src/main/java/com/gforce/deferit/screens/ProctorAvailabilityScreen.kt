// ProctorAvailabilityScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.Database
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Data class representing a window of time.
 *
 * @property startTime Formatted start time (e.g., "9:00 AM").
 * @property endTime Formatted end time (e.g., "12:00 PM").
 */
data class TimeSlot(
    val startTime: String = "",
    val endTime: String = ""
) {
    /** Preset constants for common university exam slots. */
    object MORNING {
        val value = TimeSlot("9:00 AM", "12:00 PM")
    }

    object AFTERNOON {
        val value = TimeSlot("1:00 PM", "4:00 PM")
    }

    object EVENING {
        val value = TimeSlot("5:00 PM", "8:00 PM")
    }

    private fun normalize(time: String): String {
        return time.replace(" ", "").lowercase(Locale.US)
    }

    /**
     * Converts the time slot to its integer representation (1: Morning, 2: Afternoon, 3: Evening).
     * @return An integer representing the slot type, or 0 if it doesn't match a preset.
     */
    fun toInt(): Int {
        val normStart = normalize(startTime)
        val normEnd = normalize(endTime)
        return when {
            normStart == normalize(MORNING.value.startTime) && normEnd == normalize(MORNING.value.endTime) -> 1
            normStart == normalize(AFTERNOON.value.startTime) && normEnd == normalize(AFTERNOON.value.endTime) -> 2
            normStart == normalize(EVENING.value.startTime) && normEnd == normalize(EVENING.value.endTime) -> 3
            else -> 0
        }
    }

    override fun toString(): String {
        val normStart = normalize(startTime)
        val normEnd = normalize(endTime)
        return when {
            normStart == normalize(MORNING.value.startTime) && normEnd == normalize(MORNING.value.endTime) -> "Morning: ${MORNING.value.startTime} - ${MORNING.value.endTime}"
            normStart == normalize(AFTERNOON.value.startTime) && normEnd == normalize(AFTERNOON.value.endTime) -> "Afternoon: ${AFTERNOON.value.startTime} - ${AFTERNOON.value.endTime}"
            normStart == normalize(EVENING.value.startTime) && normEnd == normalize(EVENING.value.endTime) -> "Evening: ${EVENING.value.startTime} - ${EVENING.value.endTime}"
            else -> ""
        }
    }
}

/**
 * Represents availability for a specific day of the week.
 *
 * @property day The full name of the day (e.g., "Monday").
 * @property shortDay The short name of the day (e.g., "M").
 * @property isEnabled Whether availability is set for this day.
 * @property timeSlots The list of [TimeSlot]s available on this day.
 */
data class DayAvailability(
    val day: String,
    val shortDay: String,
    val isEnabled: Boolean = false,
    val timeSlots: List<TimeSlot> = listOf(TimeSlot())
)

/**
 * Screen for Proctors to manage their recurring availability.
 *
 * This screen allows proctors to define:
 * - A valid date range for their availability (Start Date to End Date).
 * - Recurring days of the week they are available.
 * - Specific time slots (Morning, Afternoon, Evening) for each enabled day.
 *
 * It features a comprehensive conflict check logic that warns the proctor if their
 * set availability overlaps with exams they are already assigned to teach/proctor.
 *
 * @param modifier Modifier for the root layout.
 * @param userId The unique identifier of the proctor.
 * @param onBack Callback to return to the previous screen.
 * @param onSave Callback triggered after availability is successfully saved to the database.
 */
@Composable
fun ProctorAvailabilityScreen(
    modifier: Modifier = Modifier,
    userId: String = "",
    onBack: () -> Unit = {},
    onSave: () -> Unit = {}
) {
    val s = rememberScale()
    val scope = rememberCoroutineScope()
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }

    var days by remember {
        mutableStateOf(
            listOf(
                DayAvailability("Monday", "M"),
                DayAvailability("Tuesday", "Tu"),
                DayAvailability("Wednesday", "W"),
                DayAvailability("Thursday", "Th"),
                DayAvailability("Friday", "F"),
                DayAvailability("Saturday", "Sa"),
                DayAvailability("Sunday", "Su")
            )
        )
    }

    var showSavedMessage by remember { mutableStateOf(false) }
    var resolvedUserId by remember { mutableStateOf(userId) }

    // Resolve userId: if it's an Auth UID (not a direct DB key), find the internal key
    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            val result = Database.findUserRobust(userId)
            resolvedUserId = result?.first ?: userId
        }
    }

    LaunchedEffect(resolvedUserId) {
        if (resolvedUserId.isEmpty()) return@LaunchedEffect
        startDate = Database.getStartDateSimple(resolvedUserId) ?: ""
        endDate = Database.getEndDateSimple(resolvedUserId) ?: ""

        val avail = Database.getUserAvailabilitySimple(resolvedUserId)
        if (avail != null) {
            val dayToShort = mapOf(
                "Monday" to "M", "Tuesday" to "Tu", "Wednesday" to "W",
                "Thursday" to "Th", "Friday" to "F", "Saturday" to "Sa", "Sunday" to "Su"
            )

            days = days.map { day ->
                val savedSlots = avail[day.day]
                day.copy(
                    isEnabled = savedSlots != null,
                    timeSlots = savedSlots ?: listOf(TimeSlot())
                )
            }
        }
    }

    Scaffold(
        bottomBar = {
            AvailabilityBottomNavBar(
                onHomeClick = onBack,
                onAvailabilityClick = {}
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = s.dp(20))
        ) {
            Spacer(modifier = Modifier.height(s.dp(16)))

            // Top bar
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(8)))
                Text(
                    text = "Set Availability",
                    color = Color.White,
                    fontSize = s.sp(22),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(
                text = "Set the days and times you're available to proctor exams.",
                color = Color.Gray,
                fontSize = s.sp(13),
                modifier = Modifier.padding(start = s.dp(8))
            )

            Spacer(modifier = Modifier.height(s.dp(20)))

            // Date Range Section
            Text(
                text = "Date Range",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = s.dp(4))
            )

            Spacer(modifier = Modifier.height(s.dp(10)))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(s.dp(12)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    placeholder = { Text("MM/DD/YYYY", fontSize = s.sp(12)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = Color(0xFF1FA1F4),
                            modifier = Modifier.size(s.dp(18))
                        )
                    },
                    modifier = Modifier.weight(1f).height(s.dp(52)),
                    shape = RoundedCornerShape(s.dp(12)),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFF2A2A2A),
                        focusedBorderColor = Color(0xFF1FA1F4),
                        unfocusedContainerColor = Color(0xFF1E1E1E),
                        focusedContainerColor = Color(0xFF1E1E1E),
                        unfocusedTextColor = Color.White,
                        focusedTextColor = Color.White
                    ),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = s.sp(12))
                )

                Text(text = "to", color = Color.Gray, fontSize = s.sp(13))

                OutlinedTextField(
                    value = endDate,
                    onValueChange = { endDate = it },
                    placeholder = { Text("MM/DD/YYYY", fontSize = s.sp(12)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = Color(0xFF1FA1F4),
                            modifier = Modifier.size(s.dp(18))
                        )
                    },
                    modifier = Modifier.weight(1f).height(s.dp(52)),
                    shape = RoundedCornerShape(s.dp(12)),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFF2A2A2A),
                        focusedBorderColor = Color(0xFF1FA1F4),
                        unfocusedContainerColor = Color(0xFF1E1E1E),
                        focusedContainerColor = Color(0xFF1E1E1E),
                        unfocusedTextColor = Color.White,
                        focusedTextColor = Color.White
                    ),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = s.sp(12))
                )
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Recurring Days
            Text(
                text = "Recurring Days",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = s.dp(4))
            )

            Spacer(modifier = Modifier.height(s.dp(12)))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                days.forEachIndexed { index, day ->
                    Box(
                        modifier = Modifier
                            .size(s.dp(40))
                            .clip(CircleShape)
                            .background(
                                if (day.isEnabled) Color(0xFF1FA1F4) else Color(0xFF2A2A2A)
                            )
                            .border(
                                width = 1.dp,
                                color = if (day.isEnabled) Color(0xFF1FA1F4) else Color(0xFF3A3A3A),
                                shape = CircleShape
                            )
                            .clickable {
                                days = days.toMutableList().also {
                                    it[index] = day.copy(
                                        isEnabled = !day.isEnabled,
                                        timeSlots = if (!day.isEnabled && day.timeSlots.isEmpty()) listOf(TimeSlot()) else day.timeSlots
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.shortDay,
                            color = Color.White,
                            fontSize = s.sp(12),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Time Slots
            Text(
                text = "Time Slots",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = s.dp(4))
            )

            Spacer(modifier = Modifier.height(s.dp(12)))

            days.forEachIndexed { dayIndex, day ->
                if (day.isEnabled) {
                    DayTimeSlotCard(
                        day = day,
                        onAddSlot = {
                            // Max 3 slots per day (Morning, Afternoon, Evening)
                            if (day.timeSlots.size < 3) {
                                val hasMorning = day.timeSlots.any { it.startTime == "9:00 AM" && it.endTime == "12:00 PM" }
                                val hasAfternoon = day.timeSlots.any { it.startTime == "1:00 PM" && it.endTime == "4:00 PM" }
                                val hasEvening = day.timeSlots.any { it.startTime == "5:00 PM" && it.endTime == "8:00 PM" }
                                val nextSlot = when {
                                    !hasMorning -> TimeSlot.MORNING.value
                                    !hasAfternoon -> TimeSlot.AFTERNOON.value
                                    !hasEvening -> TimeSlot.EVENING.value
                                    else -> null
                                }
                                if (nextSlot != null) {
                                    days = days.toMutableList().also {
                                        it[dayIndex] = day.copy(
                                            timeSlots = day.timeSlots + nextSlot
                                        )
                                    }
                                }
                            }
                        },
                        onRemoveSlot = { slotIndex ->
                            if (day.timeSlots.size > 1) {
                                days = days.toMutableList().also {
                                    it[dayIndex] = day.copy(
                                        timeSlots = day.timeSlots.toMutableList().also { slots ->
                                            slots.removeAt(slotIndex)
                                        }
                                    )
                                }
                            }
                        },
                        onUpdateSlot = { slotIndex, updatedSlot ->
                            // Check if this time slot already exists on this day
                            val isDuplicate = day.timeSlots.filterIndexed { i, _ -> i != slotIndex }
                                .any { it.startTime == updatedSlot.startTime && it.endTime == updatedSlot.endTime }
                            if (!isDuplicate) {
                                days = days.toMutableList().also {
                                    it[dayIndex] = day.copy(
                                        timeSlots = day.timeSlots.toMutableList().also { slots ->
                                            slots[slotIndex] = updatedSlot
                                        }
                                    )
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(s.dp(12)))
                }
            }

            if (days.none { it.isEnabled }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(100))
                        .clip(RoundedCornerShape(s.dp(16)))
                        .background(Color(0xFF1E1E1E)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap a day above to set your availability",
                        color = Color.Gray,
                        fontSize = s.sp(13)
                    )
                }
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Save button or saved confirmation
            if (showSavedMessage) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(56))
                        .clip(RoundedCornerShape(s.dp(12)))
                        .background(Color(0xFF4CAF50).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✓ Availability saved successfully!",
                        color = Color(0xFF4CAF50),
                        fontSize = s.sp(14),
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                // Save button
                var conflictMessage by remember { mutableStateOf<String?>(null) }

                // Conflict warning with action buttons
                if (conflictMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(s.dp(12)))
                            .background(Color(0xFFFFC107).copy(alpha = 0.15f))
                            .padding(s.dp(12))
                    ) {
                        Column {
                            Text(
                                text = conflictMessage ?: "",
                                color = Color(0xFFFFC107),
                                fontSize = s.sp(13),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(s.dp(12)))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(s.dp(12))
                            ) {
                                Button(
                                    onClick = { conflictMessage = null },
                                    modifier = Modifier.weight(1f).height(s.dp(44)),
                                    shape = RoundedCornerShape(s.dp(12)),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A2A))
                                ) {
                                    Text("Cancel", fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val availabilityMap = days
                                                .filter { it.isEnabled }
                                                .associate { it.day to it.timeSlots }
                                            Database.setUserAvailabilitySimple(resolvedUserId, availabilityMap)
                                            Database.setStartDateSimple(resolvedUserId, startDate)
                                            Database.setEndDateSimple(resolvedUserId, endDate)
                                            conflictMessage = null
                                            showSavedMessage = true
                                            delay(3000)
                                            showSavedMessage = false
                                            onSave()
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(s.dp(44)),
                                    shape = RoundedCornerShape(s.dp(12)),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107))
                                ) {
                                    Text("Save Anyway", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(s.dp(8)))
                }

                Button(
                    onClick = {
                        val availabilityMap = days
                            .filter { it.isEnabled }
                            .associate { it.day to it.timeSlots }

                        scope.launch {
                            // Check for exam conflicts
                            conflictMessage = null
                            try {
                                val uni = Database.getUniversitySimple("Grant MacEwan University")
                                val allExams = uni?.getRooms()?.flatMap { it.getExams() }
                                    ?.distinctBy { it.getExamID() } ?: emptyList()

                                val myExams = allExams.filter { exam ->
                                    val iid = exam.getInstructorId()
                                    iid == resolvedUserId || iid == userId
                                }

                                val sdfDate = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)
                                val dayOfWeekFormat = java.text.SimpleDateFormat("EEEE", java.util.Locale.US)

                                // Parse the availability date range
                                val rangeStart = try { sdfDate.parse(startDate) } catch (e: Exception) { null }
                                val rangeEnd = try { sdfDate.parse(endDate) } catch (e: Exception) { null }

                                val conflicts = mutableListOf<String>()
                                for (exam in myExams) {
                                    try {
                                        val examDate = sdfDate.parse(exam.getDate()) ?: continue
                                        // Only check exams within the availability date range
                                        if (rangeStart != null && examDate.before(rangeStart)) continue
                                        if (rangeEnd != null && examDate.after(rangeEnd)) continue

                                        val examDay = dayOfWeekFormat.format(examDate)
                                        val examSlot = exam.getSlotInt()
                                        val matchingDay = days.find { it.day == examDay && it.isEnabled }
                                        if (matchingDay != null) {
                                            val examStart = when (examSlot) { 1 -> 9; 2 -> 13; 3 -> 17; else -> 0 }
                                            val examEnd = when (examSlot) { 1 -> 12; 2 -> 16; 3 -> 20; else -> 0 }
                                            for (ts in matchingDay.timeSlots) {
                                                val availStart = parseHour(ts.startTime)
                                                val availEnd = parseHour(ts.endTime)
                                                if (availStart < examEnd && availEnd > examStart) {
                                                    conflicts.add("${exam.getName()} on ${exam.getDate()} ($examDay)")
                                                }
                                            }
                                        }
                                    } catch (e: Exception) { /* skip parse errors */ }
                                }
                                if (conflicts.isNotEmpty()) {
                                    conflictMessage = "Warning: Your availability overlaps with your own exams:\n${conflicts.joinToString("\n• ", prefix = "• ")}"
                                }
                            } catch (e: Exception) {
                            }

                            if (conflictMessage != null) {
                                // Conflicts found — don't save yet, wait for user to choose
                            } else {
                                // No conflicts — save immediately
                                Database.setUserAvailabilitySimple(resolvedUserId, availabilityMap)
                                Database.setStartDateSimple(resolvedUserId, startDate)
                                Database.setEndDateSimple(resolvedUserId, endDate)
                                showSavedMessage = true
                                delay(3000)
                                showSavedMessage = false
                                onSave()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(56)),
                    shape = RoundedCornerShape(s.dp(12)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1FA1F4),
                        contentColor = Color.White
                    )
                ) {
                    Text("Save Availability", fontSize = s.sp(16), fontWeight = FontWeight.Bold)
                }
            } // end else (not showing saved message)

            Spacer(modifier = Modifier.height(s.dp(40)))
        }
    }
}

/**
 * Card component for displaying and editing time slots for a specific day.
 *
 * @param day The [DayAvailability] data for the day.
 * @param onAddSlot Callback when the "+" button is clicked to add a new slot.
 * @param onRemoveSlot Callback when the delete button is clicked for a slot.
 * @param onUpdateSlot Callback when a time slot is changed.
 */
@Composable
fun DayTimeSlotCard(
    day: DayAvailability,
    onAddSlot: () -> Unit,
    onRemoveSlot: (Int) -> Unit,
    onUpdateSlot: (Int, TimeSlot) -> Unit
) {
    val s = rememberScale()
    val isMaxSlots = day.timeSlots.size >= 3

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(s.dp(16)))
            .background(Color(0xFF1E1E1E))
            .padding(s.dp(16))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = day.day, color = Color.White, fontWeight = FontWeight.Bold)
            IconButton(onClick = onAddSlot, enabled = !isMaxSlots) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Add Slot",
                    tint = if (isMaxSlots) Color.Gray.copy(alpha = 0.3f) else Color(0xFF1FA1F4)
                )
            }
        }

        day.timeSlots.forEachIndexed { index, slot ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = s.dp(4)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(s.dp(8))
            ) {
                val displayText = slot.toString().ifEmpty { "Select Time" }

                // Collect times used by OTHER slots on this day (not the current one)
                val otherSlotTimes = day.timeSlots.filterIndexed { i, _ -> i != index }
                    .map { "${it.startTime}-${it.endTime}" }.toSet()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(s.dp(45))
                        .clip(RoundedCornerShape(s.dp(8)))
                        .background(Color(0xFF2A2A2A))
                        .clickable {
                            // Cycle through presets, skipping times already used by other slots
                            val allSlots = listOf(TimeSlot.MORNING.value, TimeSlot.AFTERNOON.value, TimeSlot.EVENING.value)
                            val currentIndex = when (slot.toInt()) {
                                1 -> 0; 2 -> 1; 3 -> 2; else -> -1
                            }
                            // Try each next slot in order, wrapping around
                            var nextSlot: TimeSlot? = null
                            for (offset in 1..3) {
                                val candidate = allSlots[(currentIndex + offset) % 3]
                                val candidateKey = "${candidate.startTime}-${candidate.endTime}"
                                if (candidateKey !in otherSlotTimes) {
                                    nextSlot = candidate
                                    break
                                }
                            }
                            if (nextSlot != null) {
                                onUpdateSlot(index, nextSlot)
                            }
                        }
                        .padding(horizontal = s.dp(12)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(text = displayText, color = Color.White, fontSize = s.sp(14))
                }

                if (day.timeSlots.size > 1) {
                    IconButton(onClick = { onRemoveSlot(index) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}

/**
 * Text field for manual time input (currently not used in the main UI flow).
 */
@Composable
fun TimePickerField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = s.sp(12)) },
        modifier = modifier.height(s.dp(48)),
        shape = RoundedCornerShape(s.dp(12)),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color(0xFF2A2A2A),
            focusedBorderColor = Color(0xFF1FA1F4),
            unfocusedContainerColor = Color(0xFF2A2A2A),
            focusedContainerColor = Color(0xFF2A2A2A),
            unfocusedTextColor = Color.White,
            focusedTextColor = Color.White
        ),
        singleLine = true,
        textStyle = TextStyle(fontSize = s.sp(12))
    )
}

/**
 * Bottom navigation bar for the proctor availability screen.
 */
@Composable
fun AvailabilityBottomNavBar(onHomeClick: () -> Unit, onAvailabilityClick: () -> Unit) {
    val s = rememberScale()
    NavigationBar(
        containerColor = Color(0xFF1E1E1E),
        tonalElevation = 8.dp
    ) {
        NavigationBarItem(
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home") },
            selected = false,
            onClick = onHomeClick,
            colors = NavigationBarItemDefaults.colors(
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray,
                selectedIconColor = Color(0xFF1FA1F4)
            )
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.DateRange, contentDescription = "Availability") },
            label = { Text("Availability") },
            selected = true,
            onClick = onAvailabilityClick,
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF1FA1F4),
                selectedTextColor = Color(0xFF1FA1F4)
            )
        )
    }
}

/**
 * Helper to parse the hour from a standard time string.
 * @param timeStr Time string (e.g., "9:00 AM").
 * @return The hour in 24-hour format.
 */
private fun parseHour(timeStr: String): Int {
    return try {
        val parts = timeStr.trim().split(":", " ")
        var hour = parts[0].toInt()
        val isPM = timeStr.uppercase().contains("PM")
        val isAM = timeStr.uppercase().contains("AM")
        if (isPM && hour != 12) hour += 12
        if (isAM && hour == 12) hour = 0
        hour
    } catch (e: Exception) { 0 }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ProctorAvailabilityScreenPreview() {
    val s = rememberScale()
    ProctorAvailabilityScreen()
}