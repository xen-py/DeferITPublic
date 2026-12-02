package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.DeferralRequest
import com.gforce.deferit.database.UserID
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.objects.NotifManager
import com.gforce.deferit.objects.Notification
import kotlinx.coroutines.launch

/**
 * Screen for faculty members to review and act upon deferral requests for their courses.
 * 
 * Professors can filter requests by status (Pending, Approved, Denied) and provide 
 * final decisions. Approving or denying a request automatically triggers a 
 * notification to the student.
 * 
 * @param facultyId The unique identifier of the faculty member reviewing the requests.
 * @param onBack Callback to return to the faculty dashboard.
 * @param deferralViewModel Shared ViewModel managing the state of pending and processed requests.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacultyDeferralsReviewScreen(
    facultyId: String = "",
    onBack: () -> Unit = {},
    deferralViewModel: DeferralViewModel = viewModel()
) {
    val s = rememberScale()
    var selectedFilter by remember { mutableStateOf("ALL") }
    val filters = listOf("ALL", "PENDING", "APPROVED", "DENIED")

    val pendingRequestsState = deferralViewModel.pendingRequests.collectAsState()
    val pendingRequests = pendingRequestsState.value

    val isRequestsLoadingState = deferralViewModel.isRequestsLoading.collectAsState()
    val isLoading = isRequestsLoadingState.value

    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(facultyId) {
        deferralViewModel.loadPendingRequests(facultyId)
    }

    val filteredRequests = remember(selectedFilter, pendingRequests) {
        if (selectedFilter == "ALL") pendingRequests
        else pendingRequests.filter { it.status == selectedFilter }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Deferral Requests", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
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
            // Filter Chips for categorizing requests
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(s.dp(16)),
                horizontalArrangement = Arrangement.spacedBy(s.dp(8))
            ) {
                filters.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1FA1F4),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF1E1E1E),
                            labelColor = Color.Gray
                        ),
                        border = null
                    )
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF1FA1F4))
                }
            } else if (filteredRequests.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No requests found", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(s.dp(16)),
                    verticalArrangement = Arrangement.spacedBy(s.dp(12))
                ) {
                    items(filteredRequests) { request ->
                        FacultyDeferralReviewCard(
                            request = request,
                            onApprove = {
                                deferralViewModel.updateRequestStatus(request.id, "APPROVED") { success ->
                                    if (success) {
                                        coroutineScope.launch {
                                            try {
                                                val notif = Notification("Deferral Update", "Your deferral request has been approved.", status = "NEW")
                                                val userPair = Database.findUserRobust(request.studentId) ?: return@launch
                                                val username = userPair.second.username ?: return@launch
                                                val uid = UserID.getUserId(username)
                                                NotifManager.addNotificationToDatabase(uid, notif)
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    }
                                }
                            },
                            onDeny = {
                                deferralViewModel.updateRequestStatus(request.id, "DENIED") { success ->
                                    if (success) {
                                        coroutineScope.launch {
                                            try {
                                                val notif = Notification("Deferral Update", "Your deferral request has been denied.", status = "NEW")
                                                val userPair = Database.findUserRobust(request.studentId) ?: return@launch
                                                val username = userPair.second.username ?: return@launch
                                                val uid = UserID.getUserId(username)
                                                NotifManager.addNotificationToDatabase(uid, notif)
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * A card component displaying details of a student's deferral request for faculty review.
 * 
 * Shows course info, student name (resolved from ID), status, date, reason, 
 * and additional justification details provided by the student.
 * 
 * @param request The [DeferralRequest] data.
 * @param onApprove Callback when the professor approves the request.
 * @param onDeny Callback when the professor denies the request.
 */
@Composable
fun FacultyDeferralReviewCard(
    request: DeferralRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    val s = rememberScale()
    val statusColor = when (request.status) {
        "APPROVED" -> Color(0xFF4CAF50)
        "DENIED" -> Color(0xFFF44336)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.courseCode,
                        color = Color.White,
                        fontSize = s.sp(18),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = if (request.studentName.isNotEmpty() && request.studentName != "Unknown Student")
                            request.studentName else "Student: ${request.studentId.take(10)}...",
                        color = Color.Gray,
                        fontSize = s.sp(14)
                    )
                }

                Spacer(modifier = Modifier.width(s.dp(12)))

                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(s.dp(8))
                ) {
                    Text(
                        text = request.status,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = s.dp(10), vertical = s.dp(4)),
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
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
                    Text("Reason", color = Color.Gray, fontSize = s.sp(12))
                    Text(request.reasonCategory, color = Color.White, fontSize = s.sp(14))
                }
            }

            if (request.additionalDetails.isNotEmpty()) {
                Spacer(modifier = Modifier.height(s.dp(16)))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(s.dp(8)))
                        .padding(s.dp(12))
                ) {
                    Text(
                        text = "Additional Details:",
                        color = Color.Gray,
                        fontSize = s.sp(11),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(s.dp(4)))
                    Text(
                        text = request.additionalDetails,
                        color = Color.White,
                        fontSize = s.sp(13),
                        lineHeight = 18.sp
                    )
                }
            }

            if (request.status == "PENDING") {
                Spacer(modifier = Modifier.height(s.dp(16)))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.dp(12))
                ) {
                    OutlinedButton(
                        onClick = onDeny,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF44336)),
                        border = ButtonDefaults.outlinedButtonBorder(true).copy(brush = androidx.compose.ui.graphics.SolidColor(Color(0xFFF44336).copy(alpha = 0.5f)))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(s.dp(16)))
                        Spacer(modifier = Modifier.width(s.dp(4)))
                        Text("Deny")
                    }

                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(s.dp(16)))
                        Spacer(modifier = Modifier.width(s.dp(4)))
                        Text("Approve")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun FacultyDeferralsReviewScreenPreview() {
    val s = rememberScale()
    FacultyDeferralsReviewScreen()
}