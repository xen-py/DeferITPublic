package com.gforce.deferit.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.viewmodel.DeferralViewModel

// ── Colors ────────────────────────────────────────────────────────────────────

private val DetailBg          = Color(0xFF121212)
private val DetailSurface     = Color(0xFF1E1E1E)
private val DetailCard        = Color(0xB3272727)
private val DetailAccentBlue  = Color(0xFF4A90D9)
private val DetailButtonBlue  = Color(0xFF38B6FF)
private val DetailTextPrimary = Color(0xFFFFFFFF)
private val DetailTextSecondary = Color(0xFF888888)
private val DetailTextLabel   = Color(0x99FFFFFF) // white 60% opacity

// ── Data ──────────────────────────────────────────────────────────────────────

/**
 * Data class representing the details of a specific course/class.
 *
 * @property code The course code (e.g., "CMPT 395").
 * @property instructorName The name of the instructor teaching the course.
 * @property section The section identifier (e.g., "AS01").
 * @property time The time range when the class or exam takes place.
 * @property days The days of the week or specific date.
 * @property room The physical room location.
 * @property description A long-form description of the course.
 * @property exams A list of names for exams associated with this course.
 * @property iconType The type of icon to display for this class category.
 */
data class ClassDetail(
    val code: String,
    val instructorName: String,
    val section: String,
    val time: String,
    val days: String,
    val room: String,
    val description: String,
    val exams: List<String>,
    val iconType: ClassIconType
)

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * Screen displaying the full details of a specific course and its exams.
 *
 * Provides an overview of the course, including its description, location, and scheduling info.
 * Users can initiate the deferral process for exams associated with this course from here.
 *
 * @param vm The [DeferralViewModel] shared across the deferral flow.
 * @param studentId The ID of the current student user.
 * @param classDetail The [ClassDetail] object containing the data to be displayed.
 * @param onBack Callback to return to the previous screen.
 * @param onFinish Callback triggered when the deferral flow is completed.
 */
@Suppress("SpellCheckingInspection")
@Composable
fun ClassDetailScreen(
    vm: DeferralViewModel = viewModel(),
    studentId: String = "",
    classDetail: ClassDetail = ClassDetail(
        code = "CMPT 395",
        instructorName = "Shamseldin, Shokry",
        section = "AS01",
        time = "2:00 - 3:20",
        days = "Mon/Wed",
        room = "5-323",
        description = "This course is an introduction to the fundamental concepts of software engineering. Topics include software design and analysis, software process, requirements, design patterns and testing. Team management is considered in both the lecture and in the laboratory through the use of team projects.",
        exams = listOf("Midterm 1", "Midterm 2", "Final"),
        iconType = ClassIconType.COMPUTER
    ),
    onBack: () -> Unit = {},
    onFinish: () -> Unit = {}
) {
    val s = rememberScale()
    var selectedTab by remember { mutableIntStateOf(1) }
    var showPledge by remember { mutableStateOf(false) }

    if (showPledge) {
        PledgeScreen(
            vm = vm,
            studentId = studentId,
            courseCode = classDetail.code,
            exams = classDetail.exams,
            onBack = { showPledge = false },
            onFinish = onFinish
        )
        return
    }

    Scaffold(
        containerColor = DetailBg,
        bottomBar = {
            BottomNavigationBar(
                selectedTab = selectedTab,
                onTabSelected = { index -> selectedTab = index }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // ── Scrollable top content ────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = s.dp(20))
                    .padding(bottom = 240.dp) // leave room for pinned bottom section
            ) {
                Spacer(modifier = Modifier.height(s.dp(48)))

                // ── Top Bar ───────────────────────────────────────────────────
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(32))
                            .clickable { onBack() }
                            .drawBehind { drawSharedBackArrow() }
                    )
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Text(
                        text = classDetail.code,
                        color = DetailTextPrimary,
                        fontSize = s.sp(22),
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // ── Header Card ───────────────────────────────────────────────
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(72))
                            .clip(RoundedCornerShape(s.dp(12)))
                            .background(DetailCard)
                            .drawBehind { drawClassIcon(classDetail.iconType, alpha = 0.45f) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = classDetail.code,
                            color = DetailTextPrimary,
                            fontSize = s.sp(12),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(s.dp(16)))
                    Column {
                        Text(
                            text = classDetail.instructorName,
                            color = DetailTextPrimary,
                            fontSize = s.sp(18),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(s.dp(4)))
                        Text(
                            text = classDetail.section,
                            color = DetailTextSecondary,
                            fontSize = s.sp(14)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // ── Info Pills Row ────────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    InfoPill(label = "Time",  value = classDetail.time, iconDraw = { drawClockIcon() })
                    InfoPill(label = "Days",  value = classDetail.days, iconDraw = { drawCalendarIcon() })
                    InfoPill(label = "Room",  value = classDetail.room, iconDraw = { drawRoomIcon() })
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // ── Description ───────────────────────────────────────────────
                Text(
                    text = classDetail.description,
                    color = DetailTextSecondary,
                    fontSize = s.sp(14),
                    lineHeight = 21.sp
                )
            }

            // ── Pinned bottom section ─────────────────────────────────────
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = s.dp(20))
                    .padding(bottom = s.dp(24))
            ) {
                Text(
                    text = "This Classes Exams:",
                    color = DetailTextPrimary,
                    fontSize = s.sp(18),
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(s.dp(16)))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.dp(12))
                ) {
                    classDetail.exams.forEach { examName ->
                        ExamCard(name = examName, modifier = Modifier.weight(1f))
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(16)))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(54))
                        .clip(RoundedCornerShape(s.dp(14)))
                        .background(Color(0xFF1FA1F4))
                        .clickable { showPledge = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Defer This Exam",
                        color = DetailTextPrimary,
                        fontSize = s.sp(16),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ── Info Pill ─────────────────────────────────────────────────────────────────

/**
 * A small labeled information item with a custom drawn icon.
 *
 * @param label The category label (e.g., "Time").
 * @param value The specific value to display.
 * @param iconDraw A lambda containing DrawScope calls to render the icon.
 */
@Composable
fun InfoPill(label: String, value: String, iconDraw: DrawScope.() -> Unit) {
    val s = rememberScale()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(s.dp(20))
                .drawBehind { iconDraw() }
        )
        Spacer(modifier = Modifier.width(s.dp(6)))
        Column {
            Text(text = label, color = DetailTextLabel, fontSize = s.sp(11))
            Text(text = value, color = DetailTextPrimary, fontSize = s.sp(13), fontWeight = FontWeight.SemiBold)
        }
    }
}

// ── Exam Card ─────────────────────────────────────────────────────────────────

/**
 * A small card representing an individual exam in the course detail view.
 *
 * @param name The display name of the exam.
 * @param modifier Modifier for layout and sizing.
 */
@Composable
fun ExamCard(name: String, modifier: Modifier = Modifier) {
    val s = rememberScale()
    Box(
        modifier = modifier
            .height(s.dp(80))
            .clip(RoundedCornerShape(s.dp(12)))
            .background(DetailCard)
            .clickable { },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name,
            color = DetailTextPrimary,
            fontSize = s.sp(13),
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ── Canvas Helpers ────────────────────────────────────────────────────────────

/** Draws a simple back arrow on a Canvas. */
private fun DrawScope.drawBackArrow() {
    val color = Color(0xFFFFFFFF)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = 6.dp.toPx()
    val sw = 2.2.dp.toPx()
    drawLine(color, Offset(cx + s * 0.4f, cy - s * 0.6f), Offset(cx - s * 0.4f, cy), sw)
    drawLine(color, Offset(cx - s * 0.4f, cy), Offset(cx + s * 0.4f, cy + s * 0.6f), sw)
}

/** Draws a clock icon on a Canvas. */
private fun DrawScope.drawClockIcon() {
    val c = DetailAccentBlue
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.44f
    drawCircle(c, r, Offset(cx, cy), style = Stroke(sw))
    drawLine(c, Offset(cx, cy), Offset(cx, cy - r * 0.6f), sw)
    drawLine(c, Offset(cx, cy), Offset(cx + r * 0.4f, cy), sw)
}

/** Draws a calendar grid icon on a Canvas. */
private fun DrawScope.drawCalendarIcon() {
    val c = DetailAccentBlue
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val w = size.width * 0.8f
    val h = size.height * 0.75f
    drawRoundRect(c, Offset(cx - w / 2f, cy - h * 0.3f), Size(w, h), CornerRadius(2.dp.toPx()), style = Stroke(sw))
    drawLine(c, Offset(cx - w / 2f, cy - h * 0.3f + h * 0.3f), Offset(cx + w / 2f, cy - h * 0.3f + h * 0.3f), sw)
    drawLine(c, Offset(cx - w * 0.2f, cy - h * 0.3f), Offset(cx - w * 0.2f, cy - h * 0.3f - 3.dp.toPx()), sw)
    drawLine(c, Offset(cx + w * 0.2f, cy - h * 0.3f), Offset(cx + w * 0.2f, cy - h * 0.3f - 3.dp.toPx()), sw)
}

/** Draws a navigation/compass icon representing a room location on a Canvas. */
private fun DrawScope.drawRoomIcon() {
    val c = DetailAccentBlue
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.44f
    // Outer circle
    drawCircle(c, r, Offset(cx, cy), style = Stroke(sw * 1.2f))
    val len = r * 0.52f  // half-length of needle
    val wid = r * 0.18f  // half- Diamond
    val diamond = Path().apply {
        moveTo(cx + len, cy - len)   // NE tip
        lineTo(cx + wid, cy + wid)   // SE
        lineTo(cx - len, cy + len)   // SW tip
        lineTo(cx - wid, cy - wid)   // NW
        close()
    }
    val swHalf = Path().apply {
        moveTo(cx, cy)
        lineTo(cx + wid, cy + wid)
        lineTo(cx - len, cy + len)
        lineTo(cx - wid, cy - wid)
        close()
    }
    val neHalf = Path().apply {
        moveTo(cx, cy)
        lineTo(cx - wid, cy - wid)
        lineTo(cx + len, cy - len)
        lineTo(cx + wid, cy + wid)
        close()
    }
    drawPath(neHalf, c)
    drawPath(swHalf, c.copy(alpha = 0.4f))
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, showSystemUi = true)
@Composable
fun ClassDetailScreenPreview() {
    val s = rememberScale()
    ClassDetailScreen()
}
