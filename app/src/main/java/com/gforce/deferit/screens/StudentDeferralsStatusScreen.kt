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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.database.DeferralRequest
import com.gforce.deferit.viewmodel.DeferralViewModel

/**
 * Screen displaying a list of all deferral requests submitted by the current student.
 * 
 * This screen allows students to track the progress of their requests, see which ones
 * have been approved or denied, and read any feedback comments left by faculty members.
 * 
 * @param studentId The unique identifier of the student.
 * @param onBack Callback to return to the previous screen.
 * @param deferralViewModel Shared ViewModel for managing student requests state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDeferralsStatusScreen(
    studentId: String,
    onBack: () -> Unit,
    deferralViewModel: DeferralViewModel = viewModel()
) {
    val s = rememberScale()
    val requests by deferralViewModel.studentRequests.collectAsState()
    val isLoading by deferralViewModel.isStudentRequestsLoading.collectAsState()

    // Refresh the list of requests when the screen is shown
    LaunchedEffect(studentId) {
        if (studentId.isNotEmpty()) {
            deferralViewModel.loadStudentRequests(studentId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Deferral Requests", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF1FA1F4))
                }
            } else if (requests.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("You haven't submitted any deferral requests.", color = Color.Gray, fontSize = s.sp(14))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(s.dp(16)),
                    verticalArrangement = Arrangement.spacedBy(s.dp(16))
                ) {
                    items(requests) { request ->
                        StudentDeferralStatusCard(request = request)
                    }
                }
            }
        }
    }
}

/**
 * A card component displaying the status and details of a single student deferral request.
 * 
 * Shows the course code, status (with color coding), exam date, submission date,
 * and any comments from the reviewing faculty member.
 * 
 * @param request The [DeferralRequest] data to display.
 */
@Composable
fun StudentDeferralStatusCard(request: DeferralRequest) {
    val s = rememberScale()
    val statusColor = when (request.status) {
        "APPROVED" -> Color(0xFF4CAF50)
        "REJECTED", "DENIED" -> Color(0xFFF44336)
        else -> Color(0xFFFFC107)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(s.dp(16)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
    ) {
        Column(modifier = Modifier.padding(s.dp(16))) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = request.courseCode,
                    color = Color.White,
                    fontSize = s.sp(18),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(s.dp(8))
                ) {
                    Text(
                        text = request.status,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = s.dp(10), vertical = s.dp(4)),
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(s.dp(12)))
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(s.dp(12)))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Exam Date", color = Color.Gray, fontSize = s.sp(12))
                    Text(request.examDate, color = Color.White, fontSize = s.sp(14))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Submitted On", color = Color.Gray, fontSize = s.sp(12))
                    val date = java.util.Date(request.timestamp)
                    val format = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.getDefault())
                    Text(format.format(date), color = Color.White, fontSize = s.sp(14))
                }
            }

            if (request.facultyComments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(s.dp(12)))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(s.dp(8)))
                        .padding(s.dp(12))
                ) {
                    Text("Faculty Comments:", color = Color.Gray, fontSize = s.sp(11), fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(s.dp(4)))
                    Text(request.facultyComments, color = Color.White, fontSize = s.sp(13))
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
fun StudentDeferralStatusCardPreview() {
    val s = rememberScale()
    Column(modifier = Modifier.padding(s.dp(16)), verticalArrangement = Arrangement.spacedBy(s.dp(16))) {
        StudentDeferralStatusCard(
            request = DeferralRequest(
                courseCode = "CMPT 395",
                examDate = "04/15/2026",
                status = "PENDING",
                timestamp = System.currentTimeMillis()
            )
        )
        StudentDeferralStatusCard(
            request = DeferralRequest(
                courseCode = "PHYS 126",
                examDate = "04/10/2026",
                status = "APPROVED",
                timestamp = System.currentTimeMillis(),
                facultyComments = "Approved. Please arrive 15 minutes early."
            )
        )
        StudentDeferralStatusCard(
            request = DeferralRequest(
                courseCode = "CHEM 101",
                examDate = "04/12/2026",
                status = "DENIED",
                timestamp = System.currentTimeMillis(),
                facultyComments = "Incomplete documentation provided."
            )
        )
    }
}
