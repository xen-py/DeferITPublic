package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R
import com.google.firebase.auth.FirebaseAuth

/**
 * Screen allowing users to initiate a password reset via email.
 *
 * This screen provides an interface for users who have forgotten their credentials.
 * It integrates directly with [FirebaseAuth] to send a password reset link to the
 * provided email address.
 *
 * Features:
 * - Email validation and descriptive error messaging.
 * - Loading indicator during the network request.
 * - Visual feedback for success/failure states.
 * - Link to return to the sign-in screen.
 *
 * @param modifier Modifier for the root layout.
 * @param onBackToLogin Callback to return to the [SignInScreen].
 */
@Composable
fun ForgotPasswordScreen(
    modifier: Modifier = Modifier,
    onBackToLogin: () -> Unit = {}
) {
    val s = rememberScale()
    var email by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(32))
    ) {
        Spacer(modifier = Modifier.height(s.dp(40)))

        // Small branding header
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_deferit),
                contentDescription = "DeferIT Logo",
                modifier = Modifier.size(s.dp(36)),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.width(s.dp(8)))
            Text(
                text = "DeferIT",
                color = Color.White,
                fontSize = s.sp(24),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = "Forgot your password?",
            color = Color.White,
            fontSize = s.sp(28),
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(s.dp(8)))

        Text(
            text = "Enter your email and we'll send you a link to reset your password.",
            color = Color.Gray,
            fontSize = s.sp(14)
        )

        Spacer(modifier = Modifier.height(s.dp(24)))

        // Email Input Field
        Text(
            text = "Enter your Email:",
            color = Color.White,
            fontSize = s.sp(14),
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(s.dp(8)))
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                message = null // Reset feedback when the user starts re-typing
            },
            placeholder = { Text("Email...") },
            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(s.dp(50)),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                focusedBorderColor = Color(0xFF1FA1F4),
                unfocusedLeadingIconColor = Color.White.copy(alpha = 0.7f),
                focusedLeadingIconColor = Color.White,
                unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                focusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                unfocusedTextColor = Color.White,
                focusedTextColor = Color.White
            ),
            singleLine = true,
            enabled = !isLoading
        )

        Spacer(modifier = Modifier.height(s.dp(16)))

        // Status feedback area (Error/Success messages)
        if (message != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(s.dp(12)))
                    .background(
                        if (isSuccess) Color(0xFF4CAF50).copy(alpha = 0.15f)
                        else Color(0xFFF44336).copy(alpha = 0.15f)
                    )
                    .padding(s.dp(12)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = message!!,
                    color = if (isSuccess) Color(0xFF4CAF50) else Color(0xFFF44336),
                    fontSize = s.sp(13),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(s.dp(16)))
        } else {
            Spacer(modifier = Modifier.height(s.dp(8)))
        }

        // Submit action button
        Button(
            onClick = {
                if (email.isBlank()) {
                    message = "Please enter your email address."
                    isSuccess = false
                    return@Button
                }
                isLoading = true
                message = null
                // Trigger Firebase password reset flow
                FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim())
                    .addOnSuccessListener {
                        isLoading = false
                        isSuccess = true
                        message = "Reset link sent! Check your email inbox."
                    }
                    .addOnFailureListener { e ->
                        isLoading = false
                        isSuccess = false
                        message = when {
                            e.message?.contains("no user record", ignoreCase = true) == true ->
                                "No account found with that email."
                            e.message?.contains("badly formatted", ignoreCase = true) == true ->
                                "Please enter a valid email address."
                            else -> e.localizedMessage ?: "Something went wrong. Try again."
                        }
                    }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA1F4)
            ),
            enabled = !isLoading && email.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(s.dp(24)),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = if (isSuccess) "Resend Link" else "Submit",
                    fontSize = s.sp(24),
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(s.dp(16)))

        // Navigation back to Login
        Text(
            text = "Back to login",
            color = Color.White,
            fontSize = s.sp(12),
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { onBackToLogin() }
        )

        Spacer(modifier = Modifier.weight(1.5f))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ForgotPasswordScreenPreview() {
    val s = rememberScale()
    ForgotPasswordScreen()
}