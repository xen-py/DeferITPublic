package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.DeferralRequest
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

/**
 * Screen for reviewing and managing all student deferral requests.
 * 
 * This screen is primarily used by administrators to see a global list of requests.
 * It provides functionality to:
 * - View a live list of all deferral requests from Firebase.
 * - Resolve student IDs to display names by cross-referencing the `users` node.
 * - Approve or Deny pending requests directly from the list.
 * 
 * @param onBack Callback to return to the previous screen.
 */
@Composable
fun ReviewDeferralsScreen(
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        val fakeDeferrals = listOf(
            DeferralRequest(id = "1", studentName = "Sarah Johnson", courseCode = "CMPT 395", examType = "Midterm", examDate = "Feb 10, 2026", reasonCategory = "Medical", status = "Pending"),
            DeferralRequest(id = "2", studentName = "Alex Turner", courseCode = "BIOL 107", examType = "Lab Exam", examDate = "Feb 12, 2026", reasonCategory = "Family Emergency", status = "Approved"),
            DeferralRequest(id = "3", studentName = "Jordan Lee", courseCode = "PHYS 126", examType = "Final Exam", examDate = "Feb 15, 2026", reasonCategory = "Medical", status = "Denied")
        )
        ReviewDeferralsContent(
            deferrals = fakeDeferrals,
            isLoading = false,
            onBack = onBack,
            onStatusUpdate = { _, _ -> }
        )
        return
    }

    var deferrals by remember { mutableStateOf<List<DeferralRequest>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var userNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    // Load user names first to resolve studentId to studentName
    LaunchedEffect(Unit) {
        Firebase.database.reference.child("users")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val names = mutableMapOf<String, String>()
                    for (child in snapshot.children) {
                        val dbKey = child.key ?: ""
                        val first = child.child("first").getValue(String::class.java) ?: ""
                        val last = child.child("last").getValue(String::class.java) ?: ""
                        val username = child.child("username").getValue(String::class.java) ?: ""
                        val displayName = if (first.isNotBlank() || last.isNotBlank()) {
                            "$first $last".trim()
                        } else username
                        if (dbKey.isNotEmpty()) names[dbKey] = displayName
                    }
                    userNames = names

                    // Now load deferral requests with a persistent listener
                    Firebase.database.reference.child("deferral_requests")
                        .addValueEventListener(object : ValueEventListener {
                            override fun onDataChange(snapshot: DataSnapshot) {
                                val items = mutableListOf<DeferralRequest>()
                                for (child in snapshot.children) {
                                    val studentId = child.child("studentId").getValue(String::class.java) ?: ""
                                    val studentName = names[studentId] ?: studentId.take(10)

                                    items.add(DeferralRequest(
                                        id = child.key ?: "",
                                        studentId = studentId,
                                        studentName = studentName,
                                        courseCode = child.child("courseCode").getValue(String::class.java) ?: "",
                                        examType = "Exam",
                                        examDate = child.child("examDate").getValue(String::class.java) ?: "",
                                        reasonCategory = child.child("reasonCategory").getValue(String::class.java) ?: "",
                                        additionalDetails = child.child("additionalDetails").getValue(String::class.java) ?: "",
                                        status = child.child("status").getValue(String::class.java) ?: ""
                                    ))
                                }
                                deferrals = items
                                isLoading = false
                            }

                            override fun onCancelled(error: DatabaseError) {
                                isLoading = false
                            }
                        })
                }

                override fun onCancelled(error: DatabaseError) {
                    isLoading = false
                }
            })
    }

    ReviewDeferralsContent(
        deferrals = deferrals,
        isLoading = isLoading,
        onBack = onBack,
        onStatusUpdate = { id, status ->
            Firebase.database.reference
                .child("deferral_requests").child(id)
                .child("status").setValue(status)
        }
    )
}

/**
 * Stateless content for the Deferral Review screen.
 * 
 * @param deferrals List of deferral requests to display.
 * @param isLoading Boolean indicating if data is still being loaded.
 * @param onBack Callback for the back button.
 * @param onStatusUpdate Callback to change the status of a specific request.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewDeferralsContent(
    deferrals: List<DeferralRequest>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onStatusUpdate: (String, String) -> Unit
) {
    val s = rememberScale()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review Deferrals", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
            )
        },
        containerColor = Color(0xFF121212)
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1FA1F4))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = s.dp(16)),
                verticalArrangement = Arrangement.spacedBy(s.dp(12)),
                contentPadding = PaddingValues(vertical = s.dp(16))
            ) {
                if (deferrals.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No deferral requests found.", color = Color.Gray)
                        }
                    }
                } else {
                    items(deferrals) { deferral ->
                        DeferralReviewCard(
                            deferral = deferral,
                            onApprove = {
                                onStatusUpdate(deferral.id, "APPROVED")
                            },
                            onDeny = {
                                onStatusUpdate(deferral.id, "DENIED")
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * A card component displaying the details of a single deferral request for review.
 * 
 * Provides "Approve" and "Deny" buttons if the request is in a "Pending" state.
 * 
 * @param deferral The deferral request data.
 * @param onApprove Callback when the approve button is clicked.
 * @param onDeny Callback when the deny button is clicked.
 */
@Composable
fun DeferralReviewCard(
    deferral: DeferralRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    val s = rememberScale()
    val isApproved = deferral.status.equals("Approved", ignoreCase = true)
    val isDenied = deferral.status.equals("Denied", ignoreCase = true) || deferral.status.equals("Rejected", ignoreCase = true)
    val isPending = deferral.status.equals("Pending", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        shape = RoundedCornerShape(s.dp(12))
    ) {
        Column(modifier = Modifier.padding(s.dp(16))) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = deferral.studentName,
                    color = Color.White,
                    fontSize = s.sp(18),
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = when {
                        isApproved -> Color(0xFF4CAF50).copy(alpha = 0.2f)
                        isDenied -> Color(0xFFF44336).copy(alpha = 0.2f)
                        else -> Color(0xFFFFC107).copy(alpha = 0.2f)
                    },
                    shape = RoundedCornerShape(s.dp(8))
                ) {
                    Text(
                        text = deferral.status,
                        color = when {
                            isApproved -> Color(0xFF4CAF50)
                            isDenied -> Color(0xFFF44336)
                            else -> Color(0xFFFFC107)
                        },
                        fontSize = s.sp(12),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = s.dp(8), vertical = s.dp(4))
                    )
                }
            }

            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(text = "${deferral.courseCode} — ${deferral.examType}", color = Color.Gray, fontSize = s.sp(14))
            Text(text = "Date: ${deferral.examDate}", color = Color.Gray, fontSize = s.sp(13))

            Spacer(modifier = Modifier.height(s.dp(12)))
            Text(text = "Reason: ${deferral.reasonCategory}", color = Color.White, fontSize = s.sp(14))
            if (deferral.additionalDetails.isNotEmpty()) {
                Spacer(modifier = Modifier.height(s.dp(4)))
                Text(
                    text = deferral.additionalDetails,
                    color = Color.Gray,
                    fontSize = s.sp(13),
                    lineHeight = 18.sp
                )
            }

            if (isPending) {
                Spacer(modifier = Modifier.height(s.dp(16)))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDeny,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF44336))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(s.dp(16)))
                        Spacer(modifier = Modifier.width(s.dp(4)))
                        Text("Deny")
                    }
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA1F4)),
                        shape = RoundedCornerShape(s.dp(8))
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

@Preview
@Composable
fun ReviewDeferralsScreenPreview() {
    val s = rememberScale()
    ReviewDeferralsScreen()
}