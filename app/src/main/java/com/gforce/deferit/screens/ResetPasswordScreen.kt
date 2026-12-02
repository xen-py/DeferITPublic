package com.gforce.deferit.screens


import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R

/**
 * Screen allowing users to set a new password after a successful reset flow.
 *
 * This screen provides input fields for the new password and a confirmation field.
 * It ensures that the "Continue" action is only available when both fields match
 * and are not empty.
 *
 * @param modifier Modifier for the root layout.
 * @param onContinue Callback triggered when the user successfully sets a new password.
 * @param onCancel Callback to return to the previous screen without changes.
 */
@Composable
fun ResetPasswordScreen(
    modifier: Modifier = Modifier,
    onContinue: () -> Unit = {},
    onCancel: () -> Unit = {}
) {
    val s = rememberScale()
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(32))
    ) {
        Spacer(modifier = Modifier.height(s.dp(40)))

        // Branding header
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
            text = "Reset Password",
            color = Color.White,
            fontSize = s.sp(32),
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(s.dp(16)))

        // New Password Input
        Text(
            text = "Create New Password",
            color = Color.White,
            fontSize = s.sp(14),
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(s.dp(8)))
        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            placeholder = { Text("Password...") },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            visualTransformation = PasswordVisualTransformation(),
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
            singleLine = true
        )

        Spacer(modifier = Modifier.height(s.dp(16)))

        // Confirm Password Input
        Text(
            text = "Confirm New Password",
            color = Color.White,
            fontSize = s.sp(14),
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(s.dp(8)))
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            placeholder = { Text("Password...") },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            visualTransformation = PasswordVisualTransformation(),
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
            singleLine = true
        )

        Spacer(modifier = Modifier.height(s.dp(24)))

        // Confirmation Action
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA1F4)
            ),
            enabled = newPassword.isNotEmpty() && newPassword == confirmPassword
        ) {
            Text(
                text = "Continue",
                fontSize = s.sp(24),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(s.dp(16)))

        // Cancel Action
        Button(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF4A4A4A)
            )
        ) {
            Text(
                text = "Cancel",
                fontSize = s.sp(24),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.weight(1.5f))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ResetPasswordScreenPreview() {
    val s = rememberScale()
    ResetPasswordScreen()
}