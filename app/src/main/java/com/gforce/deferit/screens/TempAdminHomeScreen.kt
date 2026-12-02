package com.gforce.deferit.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.objects.Admin
import com.gforce.deferit.objects.Exam
import com.gforce.deferit.objects.Room
import com.gforce.deferit.objects.DeferralSlot
import com.gforce.deferit.database.User
import com.gforce.deferit.database.Database
import com.gforce.deferit.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

/**
 * A temporary administrative screen used for testing and data population purposes.
 * 
 * This screen provides tools to:
 * 1. Search for students by email or username to resolve their internal database keys.
 * 2. Populate the university's base schedule with hardcoded exams and rooms.
 * 3. Populate available deferral slots for testing the request flow.
 * 4. Manually enroll a matched student into a preset list of exams.
 * 
 * @param authViewModel The [AuthViewModel] used to access the current admin's UID.
 * @param onBack Callback to return to the previous screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TempAdminHomeScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val s = rememberScale()
    var queryToSearch by remember { mutableStateOf("") }
    var targetInternalKey by remember { mutableStateOf<String?>(null) }
    var targetUserObject by remember { mutableStateOf<User?>(null) }
    var proctorUidInput by remember { mutableStateOf("qYte2jgugwcT4zvCKW69rtbVOWL2") }
    
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSearching by remember { mutableStateOf(false) }
    var isPopulating by remember { mutableStateOf(false) }
    var isEnrolling by remember { mutableStateOf(false) }
    var isPopulatingSlots by remember { mutableStateOf(false) }

    val userState by authViewModel.user.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Dashboard", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        containerColor = Color(0xFF121212)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(s.dp(24)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Student Enrollment Tool",
                fontSize = s.sp(24),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1FA1F4)
            )

            Spacer(modifier = Modifier.height(s.dp(24)))

            // 1. Search for Student
            OutlinedTextField(
                value = queryToSearch,
                onValueChange = { 
                    queryToSearch = it 
                    targetInternalKey = null
                    targetUserObject = null
                },
                label = { Text("Enter Student Email or Username") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val cleanQuery = queryToSearch.trim()
                            if (cleanQuery.isBlank()) return@IconButton
                            isSearching = true
                            scope.launch {
                                try {
                                    val result = Database.findUserRobust(cleanQuery)
                                    isSearching = false
                                    if (result != null) {
                                        targetInternalKey = result.first
                                        targetUserObject = result.second
                                        Toast.makeText(context, "Matched: ${targetUserObject?.username}", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "User not found", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    isSearching = false
                                    Toast.makeText(context, "Search error: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !isSearching
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(s.dp(24)), color = Color(0xFF1FA1F4))
                        } else {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedTextColor = Color.White,
                    focusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF1FA1F4),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
                )
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            // 2. FORCE FIND SPECIFIC ACCOUNT
            Button(
                onClick = {
                    scope.launch {
                        isSearching = true
                        val hoangUid = "OQtbKOpvcdablrbGb3td9TYC2yj1"
                        val result = Database.getUserByFirebaseUid(hoangUid)
                        isSearching = false
                        if (result != null) {
                            targetInternalKey = result.first
                            targetUserObject = result.second
                            queryToSearch = "hoangv4@mymacewan.ca"
                            Toast.makeText(context, "Record Found!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Record not found in DB", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(s.dp(40)),
                shape = RoundedCornerShape(s.dp(20)),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF673AB7))
            ) {
                Text("Auto-Find HoangV4 Account", fontSize = s.sp(12))
            }

            if (targetInternalKey != null) {
                Spacer(modifier = Modifier.height(s.dp(8)))
                Text(
                    text = "Matched Record Key: $targetInternalKey",
                    color = Color(0xFF4CAF50),
                    fontSize = s.sp(12),
                    modifier = Modifier.align(Alignment.Start)
                )
            }

            Spacer(modifier = Modifier.height(s.dp(32)))
            HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))
            Spacer(modifier = Modifier.height(s.dp(32)))

            // 3. Proctor Setup
            OutlinedTextField(
                value = proctorUidInput,
                onValueChange = { proctorUidInput = it },
                label = { Text("Assign to Proctor (UID)") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedTextColor = Color.White,
                    focusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF4CAF50),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
                )
            )
            
            Spacer(modifier = Modifier.height(s.dp(16)))

            Button(
                onClick = {
                    scope.launch {
                        isPopulating = true
                        try {
                            val room1 = Room(capacity = 40, roomID = "5-323", slotAmount = 5)
                            val room2 = Room(capacity = 60, roomID = "6-212", slotAmount = 5)
                            
                            val exams = listOf(
                                Exam("CMPT395_FINAL", "CMPT 395 - Software Engineering", "04/15/2026", 1, roomID = "5-323"),
                                Exam("MATH114_FINAL", "MATH 114 - Calculus I", "04/16/2026", 2, roomID = "6-212"),
                                Exam("PHYS124_FINAL", "PHYS 124 - Physics I", "04/17/2026", 3, roomID = "5-323")
                            )

                            exams.forEach { exam ->
                                exam.addProctor(proctorUidInput)
                                if (exam.roomID == "5-323") room1.addExam(exam) else room2.addExam(exam)
                            }
                            
                            Admin.simpleCreateUniversity(
                                universityName = "Grant MacEwan University",
                                adminIds = arrayListOf(userState?.uid ?: ""),
                                rooms = arrayListOf(room1, room2)
                            )
                            
                            Toast.makeText(context, "University schedule populated!", Toast.LENGTH_LONG).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            isPopulating = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(s.dp(52)),
                shape = RoundedCornerShape(s.dp(26)),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                enabled = !isPopulating
            ) {
                if (isPopulating) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                } else {
                    Text("1. Populate University Exams", fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(s.dp(16)))

            // NEW: Populate Deferral Slots
            Button(
                onClick = {
                    scope.launch {
                        isPopulatingSlots = true
                        try {
                            val slots = listOf(
                                DeferralSlot(date = "04/12/2026", slotType = 1, startTime = "9:00 AM", endTime = "12:00 PM", roomID = "5-323", proctorId = proctorUidInput),
                                DeferralSlot(date = "04/14/2026", slotType = 2, startTime = "1:00 PM", endTime = "4:00 PM", roomID = "6-212", proctorId = proctorUidInput),
                                DeferralSlot(date = "04/16/2026", slotType = 3, startTime = "5:00 PM", endTime = "8:00 PM", roomID = "5-323", proctorId = proctorUidInput),
                                DeferralSlot(date = "04/19/2026", slotType = 1, startTime = "9:00 AM", endTime = "12:00 PM", roomID = "6-212", proctorId = proctorUidInput),
                                DeferralSlot(date = "04/22/2026", slotType = 2, startTime = "1:00 PM", endTime = "4:00 PM", roomID = "5-323", proctorId = proctorUidInput)
                            )
                            
                            slots.forEach { Database.addDeferralSlotSimple(it) }
                            Toast.makeText(context, "5 Deferral Slots Created!", Toast.LENGTH_LONG).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            isPopulatingSlots = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(s.dp(52)),
                shape = RoundedCornerShape(s.dp(26)),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3)),
                enabled = !isPopulatingSlots
            ) {
                if (isPopulatingSlots) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                } else {
                    Text("2. Populate Deferral Sessions", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(s.dp(16)))

            // 4. Final Enrollment
            Button(
                onClick = {
                    if (targetInternalKey == null || targetUserObject == null) {
                        Toast.makeText(context, "Search for student first!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    scope.launch {
                        isEnrolling = true
                        try {
                            val myExams = listOf(
                                Exam("CMPT395_FINAL", "CMPT 395 - Software Engineering", "04/15/2026", 1, roomID = "5-323"),
                                Exam("MATH114_FINAL", "MATH 114 - Calculus I", "04/16/2026", 2, roomID = "6-212"),
                                Exam("PHYS124_FINAL", "PHYS 124 - Physics I", "04/17/2026", 3, roomID = "5-323")
                            )
                            
                            targetUserObject?.examList = ArrayList(myExams)
                            targetUserObject?.universityId = "Grant MacEwan University"
                            
                            Database.addUserSimple(targetInternalKey!!, targetUserObject!!)
                            
                            Toast.makeText(context, "SUCCESS: Enrollment complete!", Toast.LENGTH_LONG).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Enrollment Error: ${e.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            isEnrolling = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(s.dp(52)),
                shape = RoundedCornerShape(s.dp(26)),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63)),
                enabled = !isEnrolling
            ) {
                if (isEnrolling) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                } else {
                    Text("3. Enroll Match into Exams", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
