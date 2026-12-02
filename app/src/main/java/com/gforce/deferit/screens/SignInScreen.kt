package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.R
import com.gforce.deferit.viewmodel.SignUpInViewModel
import com.gforce.deferit.viewmodel.UserUiState

/**
 * Screen for existing users to sign in to their account.
 *
 * This screen provides fields for username and password, along with a "Remember me" toggle.
 * It integrates with [SignUpInViewModel] to process credentials and handles error
 * display based on the [UserUiState].
 *
 * @param modifier Modifier for the root layout.
 * @param vm The [SignUpInViewModel] managing the authentication logic.
 * @param onSignIn Callback triggered when the sign-in button is pressed, passing the "Remember me" preference.
 * @param onForgotPassword Callback to navigate to the password recovery flow.
 * @param onNavigateToSignUp Callback to switch to the account creation flow.
 */
@Composable
fun SignInScreen(
    modifier: Modifier = Modifier,
    vm: SignUpInViewModel,
    onSignIn: (Boolean) -> Unit = {},
    onForgotPassword: () -> Unit = {},
    onNavigateToSignUp: () -> Unit = {}
) {
    val s = rememberScale()
    var username by remember { mutableStateOf(vm.username.value) }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(vm.username.value.isNotEmpty()) }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val uiState by vm.uiState.collectAsState()

    // Observe UI state for error messaging
    LaunchedEffect(uiState) {
        when (uiState) {
            is UserUiState.Error -> {
                errorMessage = (uiState as UserUiState.Error).message
            }
            is UserUiState.Loading, is UserUiState.Success -> {
                errorMessage = null
            }
            else -> {}
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .verticalScroll(rememberScrollState())
    ) {
        // Branding Section
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(280))
                .clip(RoundedCornerShape(bottomStart = s.dp(24), bottomEnd = s.dp(24)))
                .background(Color(0xFF1E1E1E)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_deferit),
                contentDescription = "DeferIT Logo",
                modifier = Modifier.size(s.dp(180)),
                contentScale = ContentScale.Fit
            )
        }

        // Form Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = s.dp(32), vertical = s.dp(20))
        ) {
            Text(
                text = "Welcome back!",
                color = Color(0xFF1FA1F4),
                fontSize = s.sp(36),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(s.dp(8)))

            Text(
                text = "Sign in using your username\nand password",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Username Input
            Text(
                text = "Enter your username:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    vm.username.value = it
                },
                placeholder = { Text("Username...") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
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

            // Password Input
            Text(
                text = "Enter your password:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    vm.password.value = it
                },
                placeholder = { Text("Password...") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = Color.White.copy(alpha = 0.7f)
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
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

            // Remember Me Preference
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = rememberMe,
                    onCheckedChange = { rememberMe = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF1FA1F4),
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color.Gray
                    )
                )
                Spacer(modifier = Modifier.width(s.dp(12)))
                Text(
                    text = "Remember me",
                    color = Color.White,
                    fontSize = s.sp(14),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Inline Error Display
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s.dp(12)))
                        .background(Color(0xFFF44336).copy(alpha = 0.15f))
                        .padding(s.dp(12)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = Color(0xFFF44336),
                        fontSize = s.sp(13),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(s.dp(12)))
            }

            // Action Button
            Button(
                onClick = {
                    onSignIn(rememberMe)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(s.dp(52)),
                shape = RoundedCornerShape(s.dp(60)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1FA1F4)
                )
            ) {
                Text(
                    text = "Sign In",
                    fontSize = s.sp(24),
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(s.dp(16)))

            // Password Recovery
            Text(
                text = "Forgot your password?",
                color = Color.White,
                fontSize = s.sp(12),
                fontWeight = FontWeight.Bold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { onForgotPassword() }
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            // Switch to Registration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Don't have an account? ",
                    color = Color.Gray,
                    fontSize = s.sp(12)
                )
                Text(
                    text = "Sign Up",
                    color = Color(0xFF1FA1F4),
                    fontSize = s.sp(12),
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { onNavigateToSignUp() }
                )
            }

            Spacer(modifier = Modifier.height(s.dp(20)))
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun SignInScreenPreview() {
    val s = rememberScale()
    SignInScreen(vm = viewModel())
}