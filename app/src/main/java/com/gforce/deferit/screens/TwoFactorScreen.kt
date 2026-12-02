// TwoFactorScreen.kt
package com.gforce.deferit.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R
import com.gforce.deferit.viewmodel.SignUpInViewModel

/**
 * Screen for two-factor authentication or additional email verification.
 * 
 * This screen prompts the user to check their email for a verification link
 * or a sign-in code. It handles the UI state for sending and resending
 * the verification email.
 * 
 * @param modifier Modifier for the root layout.
 * @param vm The [SignUpInViewModel] managing the sign-in state.
 * @param onSend Callback to trigger sending the verification email.
 * @param onResendEmail Callback to trigger resending the verification email.
 */
@Composable
fun TwoFactorScreen(
    modifier: Modifier = Modifier,
    vm: SignUpInViewModel,
    onSend: () -> Unit = {},
    onResendEmail: () -> Unit = {}
) {
    val s = rememberScale()
    val buttonText = remember { mutableStateOf("Send Email") }

    LaunchedEffect(vm.sendPressed.collectAsState().value) {

        if (vm.sendPressed.value) {
            buttonText.value = "Email Sent"
        }

    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(32))
    ) {
        Spacer(modifier = Modifier.height(s.dp(40)))

        // Branding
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

        // Instruction Text
        Text(
            text = "Verify your email for DeferIT before you can continue",
            color = Color.White,
            fontSize = s.sp(28),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 40.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(s.dp(16)))

        Text(
            text = "Please check your email for a link",
            color = Color.Gray,
            fontSize = s.sp(14),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(s.dp(24)))

        // Action Button
        Button(
            onClick = onSend,
            enabled = !vm.sendPressed.collectAsState().value,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),

            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA1F4),
                disabledContentColor = Color.Gray
            )
        ) {
            Text(
                text = buttonText.value,
                fontSize = s.sp(24),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(s.dp(16)))

        // Resend Option
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = "Didn't receive an email? ",
                color = Color(0xFF1FA1F4),
                fontSize = s.sp(12)
            )
            Text(
                text = "Resend Email",
                color = Color.White,
                fontSize = s.sp(12),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onResendEmail() }
            )
        }

        Spacer(modifier = Modifier.weight(1.5f))
    }
}


@SuppressLint("ViewModelConstructorInComposable")
@Preview(showBackground = true, widthDp = 360, heightDp = 800, showSystemUi = true)
@Composable
fun TwoFactorScreenPreview() {
    val s = rememberScale()
    val context = LocalContext.current
    TwoFactorScreen(
        modifier = Modifier,
        vm = SignUpInViewModel(context.applicationContext as android.app.Application),
        onSend = {},
        onResendEmail = {}
    )
}
