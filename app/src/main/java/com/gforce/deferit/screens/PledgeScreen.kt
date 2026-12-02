package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.R
import com.gforce.deferit.viewmodel.DeferralViewModel

// ── Colors ────────────────────────────────────────────────────────────────────

private val PledgeBg            = Color(0xFF121212)
private val PledgeAccent        = Color(0xFF1FA1F4)
private val PledgeTextPrimary   = Color(0xFFFFFFFF)
private val PledgeTextSecondary = Color(0xFFAAAAAA)
private val PledgeProgressBg    = Color(0xFF2A2A2A)

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * Screen displaying the academic integrity pledge that students must accept before requesting a deferral.
 * 
 * It outlines the consequences of providing false information and requires explicit
 * agreement to the university's terms and conditions.
 * 
 * @param vm The [DeferralViewModel] shared across the deferral flow.
 * @param studentId The unique identifier of the student.
 * @param courseCode The code of the course for which the deferral is being requested.
 * @param exams List of exams available for selection in the next step.
 * @param currentStep Progress indicator (current step).
 * @param totalSteps Progress indicator (total steps).
 * @param onAccept Callback triggered when the student accepts the pledge.
 * @param onBack Callback to return to the previous screen.
 * @param onFinish Callback triggered when the entire flow is completed.
 */
@Suppress("SpellCheckingInspection")
@Composable
fun PledgeScreen(
    vm: DeferralViewModel = viewModel(),
    studentId: String = "",
    courseCode: String = "CMPT 395",
    exams: List<String> = emptyList(),
    currentStep: Int = 1,
    totalSteps: Int = 4,
    onAccept: () -> Unit = {},
    onBack: () -> Unit = {},
    onFinish: () -> Unit = {}
) {
    val s = rememberScale()
    var selectedTab by remember { mutableIntStateOf(1) }
    var showForm by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    if (showForm) {
        ExamFormScreen(
            vm = vm,
            studentId = studentId,
            courseCode = courseCode,
            exams = if (exams.isNotEmpty()) exams else listOf("Midterm 1", "Midterm 2", "Final"),
            onBack = { showForm = false },
            onNext = onFinish,
            onFinish = onFinish
        )
        return
    }

    Scaffold(
        containerColor = PledgeBg,
        bottomBar = {
            // Navigation disabled during the integrity check flow
            Box(modifier = Modifier.alpha(0.5f)) {
                BottomNavigationBar(
                    selectedTab = selectedTab,
                    onTabSelected = { /* Navigation disabled in flow */ }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        val viewPortHeight = size.height
                        val totalContentHeight = scrollState.maxValue.toFloat() + viewPortHeight
                        if (totalContentHeight > viewPortHeight) {
                            val scrollbarHeight = (viewPortHeight / totalContentHeight) * viewPortHeight
                            val scrollbarOffset = if (scrollState.maxValue > 0) {
                                (scrollState.value.toFloat() / scrollState.maxValue.toFloat()) * (viewPortHeight - scrollbarHeight)
                            } else 0f
                            
                            drawRoundRect(
                                color = PledgeAccent.copy(alpha = 0.5f),
                                topLeft = Offset(size.width - 6.dp.toPx(), scrollbarOffset),
                                size = Size(3.dp.toPx(), scrollbarHeight),
                                cornerRadius = CornerRadius(1.5.dp.toPx())
                            )
                        }
                    }
                    .verticalScroll(scrollState)
                    .padding(horizontal = s.dp(20))
                    .padding(bottom = s.dp(24))
            ) {
                Spacer(modifier = Modifier.height(s.dp(48)))

                // Header with back arrow
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(s.dp(32))
                            .clickable { onBack() }
                            .drawBehind { drawSharedBackArrow() }
                    )
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Text(
                        text = courseCode,
                        color = PledgeTextPrimary,
                        fontSize = s.sp(22),
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // Step Progress Indicator
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$currentStep of $totalSteps Steps",
                        color = PledgeTextSecondary,
                        fontSize = s.sp(13)
                    )
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.dp(3))
                            .clip(RoundedCornerShape(2.dp))
                            .background(PledgeProgressBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(currentStep.toFloat() / totalSteps.toFloat())
                                .height(s.dp(3))
                                .clip(RoundedCornerShape(2.dp))
                                .background(PledgeAccent)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(32)))

                // Visual Illustration
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(280)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.clouds),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.dp(200))
                            .align(Alignment.BottomCenter)
                    )
                    Image(
                        painter = painterResource(id = R.drawable.smart_people),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.dp(280))
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(32)))

                // Integrity Points
                PledgePoint(
                    number = "1.",
                    text = "Providing false or misleading information to gain an academic advantage is a breach of the Student Academic Integrity Policy and may result in disciplinary action."
                )
                Spacer(modifier = Modifier.height(s.dp(16)))
                PledgePoint(
                    number = "2.",
                    text = "The student must be available to write the exam at the date and time assigned by the Office of the University Registrar."
                )
                Spacer(modifier = Modifier.height(s.dp(16)))
                PledgePoint(
                    number = "3.",
                    text = "I accept all terms and conditions set forth by the University regarding deferred examinations."
                )

                Spacer(modifier = Modifier.height(s.dp(20)))

                // Policy Link
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = PledgeTextSecondary, fontSize = s.sp(13))) {
                            append("For more information, go to ")
                        }
                        withStyle(SpanStyle(
                            color = PledgeAccent,
                            fontSize = s.sp(13),
                            textDecoration = TextDecoration.Underline
                        )) {
                            append("https://www.macewan.ca/c/policies/student_deferrals_procedure_2025.pdf")
                        }
                    }
                )

                Spacer(modifier = Modifier.height(s.dp(24)))

                // Accept and Continue Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(54))
                        .clip(RoundedCornerShape(s.dp(14)))
                        .background(PledgeAccent)
                        .clickable { onAccept(); showForm = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "I Accept",
                        color = PledgeTextPrimary,
                        fontSize = s.sp(16),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * A numbered point in the integrity pledge list.
 * 
 * @param number The bullet point number.
 * @param text The descriptive text of the point.
 */
@Composable
fun PledgePoint(number: String, text: String) {
    val s = rememberScale()
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = number,
            color = PledgeTextSecondary,
            fontSize = s.sp(14),
            modifier = Modifier.width(s.dp(24))
        )
        Text(
            text = text,
            color = PledgeTextSecondary,
            fontSize = s.sp(14),
            lineHeight = 21.sp
        )
    }
}

// ── Preview ───────────────────────────────────────────────────────────────────

@Preview(showBackground = true, backgroundColor = 0xFF121212, showSystemUi = true)
@Composable
fun PledgeScreenPreview() {
    val s = rememberScale()
    PledgeScreen()
}
