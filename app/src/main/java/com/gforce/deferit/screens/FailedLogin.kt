package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R

/**
 * Screen displayed when a login attempt fails.
 * 
 * Provides feedback to the user that their credentials were incorrect or there
 * was an authentication error, and offers a way to navigate back to the sign-in screen.
 * 
 * @param modifier Modifier for the root layout.
 * @param onTryAgain Callback to return to the [SignInScreen] or retry the login process.
 */
@Composable
fun FailedLoginScreen(
    modifier: Modifier = Modifier,
    onTryAgain: () -> Unit = {}
) {
    val s = rememberScale()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(40))
            .padding(bottom = s.dp(60)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))

        // Logo
        Image(
            painter = painterResource(id = R.drawable.logo_deferit),
            contentDescription = "DeferIT Logo",
            modifier = Modifier.fillMaxWidth(0.8f),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.height(s.dp(26)))

        // App Name
        Text(
            text = "DeferIT",
            color = Color.White,
            fontSize = s.sp(48),
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(s.dp(48)))

        // Failed Login Message
        Text(
            text = "Login Failed",
            color = Color(0xFFE57373),
            fontSize = s.sp(32),
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Please check your credentials and try again.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = s.sp(16),
            fontWeight = FontWeight.Normal,
            modifier = Modifier.padding(top = s.dp(8))
        )

        Spacer(modifier = Modifier.weight(1f))

        // Try Again Button
        Button(
            onClick = onTryAgain,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA1F4)
            )
        ) {
            Text(
                text = "Try Again",
                fontSize = s.sp(24),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun FailedLoginScreenPreview() {
    val s = rememberScale()
    FailedLoginScreen()
}
