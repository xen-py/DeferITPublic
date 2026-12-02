package com.gforce.deferit.screens


import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gforce.deferit.R
import com.gforce.deferit.viewmodel.SignUpInViewModel
import com.gforce.deferit.viewmodel.UserUiState

/**
 * Screen for new user registration.
 *
 * This screen provides a form for users to enter their personal details (Name, Username, Email, Password)
 * and create an account. it synchronizes input with the [SignUpInViewModel] and displays
 * error feedback via Toasts based on the [UserUiState].
 *
 * @param modifier Modifier for the root layout.
 * @param vm The [SignUpInViewModel] that manages registration logic and state.
 * @param onSignUpSuccess Callback triggered when the registration process is successfully initiated.
 * @param onNavigateToSignIn Callback to switch to the [SignInScreen].
 */
@Composable
fun SignUpScreen(
    modifier: Modifier = Modifier,
    vm: SignUpInViewModel,
    onSignUpSuccess: () -> Unit = {},
    onNavigateToSignIn: () -> Unit = {}
) {
    val s = rememberScale()
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var termsAccepted by remember { mutableStateOf(false) }

    val uiState by vm.uiState.collectAsState()
    val context = LocalContext.current

    // Observe UI state for error feedback
    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is UserUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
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

        // Registration Form
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = s.dp(32), vertical = s.dp(20))
        ) {
            Text(
                text = "Hello!",
                color = Color.White,
                fontSize = s.sp(36),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(s.dp(20)))

            // First Name
            Text(
                text = "First Name:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = firstName,
                onValueChange = { firstName = it
                    vm.firstName.value = firstName
                },
                placeholder = { Text("First name...") },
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

            // Last Name
            Text(
                text = "Last Name:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = lastName,
                onValueChange = { lastName = it
                    vm.lastName.value = lastName
                },
                placeholder = { Text("Last name...") },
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

            // Username
            Text(
                text = "Create a Username:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it
                    vm.username.value = username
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

            // Email
            Text(
                text = "Enter your Email:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it
                    vm.email.value = email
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
                singleLine = true
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            // Password
            Text(
                text = "Create a password:",
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(s.dp(8)))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it
                    vm.password.value = password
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

            Spacer(modifier = Modifier.height(s.dp(8)))

            // Password Policy Info
            Text(
                text = "Must Include:",
                color = Color.White,
                fontSize = s.sp(12),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "• 8+ Characters          • 1+ numbers\n• Upper & Lowercase  • 1+ Special Characters",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = s.sp(11),
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(s.dp(16)))

            // Legal Agreement
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = termsAccepted,
                    onCheckedChange = { termsAccepted = it},
                    colors = CheckboxDefaults.colors(
                        uncheckedColor = Color.White,
                        checkedColor = Color(0xFF1FA1F4)
                    )
                )
                Text(
                    text = "I agree to the ",
                    color = Color.White,
                    fontSize = s.sp(12)
                )
                Text(
                    text = "terms and conditions",
                    color = Color.White,
                    fontSize = s.sp(12),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(s.dp(20)))

            // Action Button
            Button(
                onClick = {
                    onSignUpSuccess()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(s.dp(52)),
                shape = RoundedCornerShape(s.dp(60)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1FA1F4)
                ),
                enabled = termsAccepted && uiState != UserUiState.Loading
            ) {
                if (uiState == UserUiState.Loading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                } else {
                    Text(
                        text = "Sign Up",
                        fontSize = s.sp(24),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(s.dp(12)))

            // Switch to Login
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already have an account? ",
                    color = Color.Gray,
                    fontSize = s.sp(12)
                )
                Text(
                    text = "Sign In",
                    color = Color(0xFF1FA1F4),
                    fontSize = s.sp(12),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onNavigateToSignIn() }
                )
            }

            Spacer(modifier = Modifier.height(s.dp(20)))
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun SignUpScreenPreview() {
    val s = rememberScale()
    SignUpScreen(vm = viewModel())//causes a warning but no worries
}