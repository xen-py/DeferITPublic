package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R

// ── Colors ────────────────────────────────────────────────────────────────────

private val SuccessBg          = Color(0xFF121212)
private val SuccessAccent      = Color(0xFF1FA1F4)
private val SuccessTextPrimary = Color(0xFFFFFFFF)
private val SuccessTextBody    = Color(0xFFCCCCCC)

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * Screen displayed to the student after a deferral request has been successfully submitted.
 *
 * This screen provides visual confirmation of the submission and informs the student
 * about the expected response time. It serves as a final landing page for the
 * deferral request flow.
 *
 * @param onReturnHome Callback triggered when the "Return To Home" button is clicked.
 */
@Suppress("SpellCheckingInspection")
@Composable
fun SubmissionSuccessScreen(
    onReturnHome: () -> Unit = {}
) {
    val s = rememberScale()
    Scaffold(
        containerColor = SuccessBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = s.dp(24))
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(s.dp(56)))

                // Title
                Text(
                    text = "Request Successfully Submitted!",
                    color = SuccessTextPrimary,
                    fontSize = s.sp(22),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 30.sp
                )

                Spacer(modifier = Modifier.height(s.dp(32)))

                // Illustration (checkmark behind, group in front)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(300)),
                    contentAlignment = Alignment.Center
                ) {
                    // Checkmark circle behind
                    Image(
                        painter = painterResource(id = R.drawable.checkmark),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(s.dp(260))
                    )
                    // Two people on top
                    Image(
                        painter = painterResource(id = R.drawable.group),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.dp(300))
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(32)))

                // Informational body text
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = SuccessTextBody, fontSize = s.sp(15))) {
                            append("Thank you for submitting your deferred exam request. The university is currently reviewing your application. You can expect a response in your student email within ")
                        }
                        withStyle(SpanStyle(color = SuccessTextPrimary, fontSize = s.sp(15), fontWeight = FontWeight.Bold)) {
                            append("4 business days")
                        }
                        withStyle(SpanStyle(color = SuccessTextBody, fontSize = s.sp(15))) {
                            append(".")
                        }
                    },
                    textAlign = TextAlign.Start,
                    lineHeight = 23.sp
                )

                Spacer(modifier = Modifier.weight(1f))

                // Action button to go back to the home dashboard
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(54))
                        .clip(RoundedCornerShape(s.dp(14)))
                        .background(SuccessAccent)
                        .clickable { onReturnHome() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Return To Home",
                        color = SuccessTextPrimary,
                        fontSize = s.sp(16),
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(24)))
            }
        }
    }
}

// ── Preview ───────────────────────────────────────────────────────────────────

@Preview(showBackground = true, backgroundColor = 0xFF121212, showSystemUi = true)
@Composable
fun SubmissionSuccessScreenPreview() {
    val s = rememberScale()
    SubmissionSuccessScreen()
}