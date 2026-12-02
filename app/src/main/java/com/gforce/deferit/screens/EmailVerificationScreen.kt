package com.gforce.deferit.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Screen presented to users after registration to verify their email address.
 *
 * This screen informs the user that a verification link has been sent and provides
 * options to resend the email (with a cooldown) or check the current verification status.
 *
 * @param modifier Modifier for the root layout.
 * @param emailSent Boolean indicating if the initial verification email was successfully sent.
 * @param isSending Boolean indicating if a "Resend" operation is currently in progress.
 * @param onSendVerificationEmail Suspend function to trigger a new verification email.
 * @param onCheckVerification Callback to trigger a manual check of the user's verification status.
 */
@Composable
fun EmailVerificationScreen(
    modifier: Modifier = Modifier,
    emailSent: Boolean,
    isSending: Boolean,
    onSendVerificationEmail: suspend () -> Boolean,
    onCheckVerification: () -> Unit,
) {
    val s = rememberScale()
    var cooldown by remember { mutableIntStateOf(30) }
    val scope = rememberCoroutineScope()

    // Manage the resend button cooldown timer
    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown--
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = s.dp(32)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo_deferit),
            contentDescription = "DeferIT Logo",
            modifier = Modifier.size(s.dp(180)),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.height(s.dp(32)))

        Text(
            text = "Verify Your Email",
            color = Color.White,
            fontSize = s.sp(32),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(s.dp(16)))

        Text(
            text = if (emailSent)
                "A verification email has been sent to your email address. Please check your inbox and click the link to verify your account."
            else "Failed to send verification email. Please try again.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = s.sp(16),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(s.dp(32)))

        // Resend Button with Cooldown
        Button(
            onClick = {
                if (cooldown == 0) {
                    scope.launch {
                        if (onSendVerificationEmail()) {
                            cooldown = 30
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (cooldown > 0) Color.Gray else Color(0xFF1FA1F4)
            ),
            enabled = !isSending && cooldown == 0
        ) {
            Text(
                text = if (cooldown > 0) "Resend Email in $cooldown" else "Resend Email",
                fontSize = s.sp(20),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(s.dp(16)))

        // Status Check Button
        OutlinedButton(
            onClick = onCheckVerification,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            border = BorderStroke(1.dp, Color(0xFF1FA1F4)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color(0xFF1FA1F4)
            )
        ) {
            Text(
                text = "I've Verified My Email",
                fontSize = s.sp(20),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun EmailVerificationScreenPreview() {
    val s = rememberScale()
    EmailVerificationScreen(
        emailSent = true,
        isSending = false,
        onSendVerificationEmail = { true },
        onCheckVerification = {}
    )
}
