package com.gforce.deferit.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.DeferralRequest
import androidx.compose.material3.CircularProgressIndicator

// ── Colors ────────────────────────────────────────────────────────────────────

private val StatsBg          = Color(0xFF121212)
private val StatsCard        = Color(0xFF1E1E1E)
private val StatsTextPrimary = Color(0xFFFFFFFF)
private val StatsTextMuted   = Color(0xFF888888)
private val StatsAccent      = Color(0xFF1FA1F4)

// ── Data models ───────────────────────────────────────────────────────────────

/**
 * Encapsulates all profile and academic data for a student.
 *
 * @property name The student's full name.
 * @property studentId The database identifier for the student.
 * @property email Primary contact email.
 * @property semester Current academic term (e.g., "Winter 2026").
 * @property totalDeferrals Cumulative count of all deferral requests.
 * @property approvedDeferrals Count of requests with "APPROVED" status.
 * @property pendingDeferrals Count of requests with "PENDING" status.
 * @property deniedDeferrals Count of requests with "DENIED" or "REJECTED" status.
 * @property enrolledCourses List of course codes the student is currently registered in.
 */
data class StudentProfile(
    val name: String,
    val studentId: String,
    val email: String,
    val semester: String,
    val totalDeferrals: Int,
    val approvedDeferrals: Int,
    val pendingDeferrals: Int,
    val deniedDeferrals: Int,
    val enrolledCourses: List<String>
)

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * Screen displaying a student's personal profile and deferral statistics.
 *
 * This screen provides:
 * - Profile summary (Name, ID, Email).
 * - Status counters (Approved, Pending, Denied).
 * - An animated circular progress chart showing the percentage of exams deferred this semester.
 * - A list of currently enrolled courses.
 *
 * It uses [LaunchedEffect] to fetch user data and deferral history from the [Database].
 *
 * @param studentId The unique ID of the student whose profile is being viewed.
 * @param onBack Callback to return to the previous screen.
 */
@Composable
fun StudentStatsScreen(
    studentId: String = "",
    onBack: () -> Unit = {},
    onNavigateToHome: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {}
) {
    val s = rememberScale()
    var animated by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var profile by remember { mutableStateOf<StudentProfile?>(null) }

    LaunchedEffect(studentId) {
        if (studentId.isEmpty()) {
            isLoading = false
            return@LaunchedEffect
        }
        try {
            // Resolve student identity and fetch their requests
            val result = Database.findUserRobust(studentId)
            val internalId = result?.first ?: studentId
            val user = result?.second

            val requests = Database.getDeferralRequestsForStudentSimple(internalId) ?: emptyList()
            val enrolledExams = user?.getExams()
                ?.map { it.getName().substringBefore(" - ") }
                ?.distinct()
                ?: emptyList()

            val total = requests.size
            val approved = requests.count { it.status == "APPROVED" }
            val pending = requests.count { it.status == "PENDING" }
            val denied = requests.count { it.status == "DENIED" || it.status == "REJECTED" }

            profile = StudentProfile(
                name = user?.getName()?.takeIf { it.isNotBlank() } ?: "Student",
                studentId = internalId,
                email = user?.email ?: "",
                semester = "Winter 2026",
                totalDeferrals = total,
                approvedDeferrals = approved,
                pendingDeferrals = pending,
                deniedDeferrals = denied,
                enrolledCourses = enrolledExams
            )
        } finally {
            isLoading = false
            animated = true
        }
    }

    if (isLoading) {
        Scaffold(containerColor = StatsBg) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = StatsAccent)
            }
        }
        return
    }

    val displayProfile = profile ?: StudentProfile(
        name = "Unknown", studentId = "", email = "", semester = "",
        totalDeferrals = 0, approvedDeferrals = 0, pendingDeferrals = 0,
        deniedDeferrals = 0, enrolledCourses = emptyList()
    )

    Scaffold(
        containerColor = StatsBg,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = s.dp(20))
                .padding(bottom = s.dp(32))
        ) {
            Spacer(modifier = Modifier.height(s.dp(48)))

            // Header Row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(s.dp(36))
                        .clip(CircleShape)
                        .background(StatsCard)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = StatsTextPrimary,
                        modifier = Modifier.size(s.dp(20))
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(12)))
                Text(text = "Student Profile", color = StatsTextPrimary, fontSize = s.sp(22), fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Profile Info Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(s.dp(16)))
                    .background(StatsCard)
                    .padding(s.dp(20))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(56))
                            .clip(CircleShape)
                            .background(StatsAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Outlined.AccountCircle, contentDescription = null, tint = StatsAccent, modifier = Modifier.size(s.dp(36)))
                    }
                    Spacer(modifier = Modifier.width(s.dp(16)))
                    Column {
                        Text(text = displayProfile.name, color = StatsTextPrimary, fontSize = s.sp(18), fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "ID: ${displayProfile.studentId}", color = StatsTextMuted, fontSize = s.sp(13))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = displayProfile.email, color = StatsTextMuted, fontSize = s.sp(12), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(16)))

            // ── Summary Stat Pills ────────────────────────────────────────
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(s.dp(10))) {
                StatPill("Total",    displayProfile.totalDeferrals.toString(),    Color(0xFF888888), Modifier.weight(1f))
                StatPill("Approved", displayProfile.approvedDeferrals.toString(), Color(0xFF4CAF50), Modifier.weight(1f))
                StatPill("Pending",  displayProfile.pendingDeferrals.toString(),  Color(0xFFFFC107), Modifier.weight(1f))
                StatPill("Denied",   displayProfile.deniedDeferrals.toString(),   Color(0xFFF44336), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Animated Deferral Percentage Card
            SectionHeader("Deferrals This Semester")
            Spacer(modifier = Modifier.height(s.dp(12)))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(s.dp(16)))
                    .background(StatsCard)
                    .padding(s.dp(20))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(24))) {
                    val totalCourses = displayProfile.enrolledCourses.size.coerceAtLeast(1)
                    val deferredCourses = displayProfile.totalDeferrals
                    val semesterPercent = if (totalCourses > 0) ((deferredCourses.toFloat() / totalCourses) * 100).toInt().coerceIn(0, 100) else 0
                    val animSemester by animateFloatAsState(
                        targetValue   = if (animated) semesterPercent / 100f else 0f,
                        animationSpec = tween(1000),
                        label         = "semester_pie"
                    )
                    Box(
                        modifier = Modifier.size(s.dp(130)).drawBehind { drawHollowPie(animSemester, StatsAccent, Color(0xFF2A2A2A)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "$semesterPercent%", color = StatsTextPrimary, fontSize = s.sp(22), fontWeight = FontWeight.Bold)
                            Text(text = "deferred", color = StatsTextMuted, fontSize = s.sp(11))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(s.dp(10))) {
                        SemesterStatRow("Classes",  totalCourses.toString(),   StatsTextPrimary)
                        SemesterStatRow("Deferred", deferredCourses.toString(), StatsAccent)
                        SemesterStatRow("Semester", displayProfile.semester,  StatsTextMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // List of Enrolled Course Codes
            SectionHeader("Enrolled Courses")
            Spacer(modifier = Modifier.height(s.dp(12)))

            Column(verticalArrangement = Arrangement.spacedBy(s.dp(8))) {
                displayProfile.enrolledCourses.forEach { course ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(s.dp(12)))
                            .background(StatsCard)
                            .padding(horizontal = s.dp(16), vertical = s.dp(14)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(s.dp(8)).clip(CircleShape).background(StatsAccent))
                        Spacer(modifier = Modifier.width(s.dp(12)))
                        Text(text = course, color = StatsTextPrimary, fontSize = s.sp(14), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

// ── Sub-composables ───────────────────────────────────────────────────────────

@Composable
private fun SemesterStatRow(label: String, value: String, color: Color) {
    val s = rememberScale()
    Column {
        Text(text = label, color = StatsTextMuted, fontSize = s.sp(11))
        Text(text = value, color = color, fontSize = s.sp(14), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SectionHeader(title: String) {
    val s = rememberScale()
    Text(text = title, color = StatsTextPrimary, fontSize = s.sp(16), fontWeight = FontWeight.Bold)
}

@Composable
private fun StatPill(label: String, value: String, color: Color, modifier: Modifier) {
    val s = rememberScale()
    Column(
        modifier = modifier.clip(RoundedCornerShape(s.dp(12))).background(StatsCard).padding(vertical = s.dp(12)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, color = color, fontSize = s.sp(20), fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, color = StatsTextMuted, fontSize = s.sp(11))
    }
}

// ── Canvas: Hollow Pie ────────────────────────────────────────────────────────

/** Draws a hollow circular progress ring on a Canvas. */
private fun DrawScope.drawHollowPie(fraction: Float, fillColor: Color, trackColor: Color) {
    val strokeW = 24.dp.toPx()
    val inset   = strokeW / 2f
    val topLeft = Offset(inset, inset)
    val arcSize = Size(size.width - strokeW, size.height - strokeW)
    drawArc(color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeW))
    drawArc(color = fillColor,  startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeW, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

// ── Preview ───────────────────────────────────────────────────────────────────

@Preview(showBackground = true, backgroundColor = 0xFF121212, showSystemUi = true)
@Composable
fun StudentStatsScreenPreview() {
    val s = rememberScale()
    StudentStatsScreen(studentId = "")
}