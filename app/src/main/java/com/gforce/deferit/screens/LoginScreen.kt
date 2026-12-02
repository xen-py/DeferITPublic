// LoginScreen.kt
package com.gforce.deferit.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The initial landing screen of the application.
 *
 * This screen features an animated introduction sequence where the logo scales up,
 * followed by the app name and action buttons fading in. It serves as the primary
 * entry point for unauthenticated users to either sign in or create a new account.
 *
 * @param onGetStarted Callback invoked when the "Create an account" text is clicked.
 * @param onAlreadyHaveAccount Callback invoked when the "Sign In" button is clicked.
 */
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onGetStarted: () -> Unit = {},
    onAlreadyHaveAccount: () -> Unit = {}
) {
    val s = rememberScale()
    // Animation states
    val logoScale = remember { Animatable(0.3f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val buttonsAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Phase 1: Logo fades in + scales up (0 - 1.2s)
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
        }

        // Phase 2: "DeferIT" text fades in (starts after 0.8s)
        delay(800)
        launch {
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
            )
        }

        // Phase 3: Action buttons fade in (starts after 1.5s total)
        delay(700)
        launch {
            buttonsAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(40))
            .padding(bottom = s.dp(60)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))

        // App Logo
        Image(
            painter = painterResource(id = R.drawable.logo_deferit),
            contentDescription = "DeferIT Logo",
            modifier = Modifier
                .size(s.dp(220))
                .scale(logoScale.value)
                .alpha(logoAlpha.value),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.height(s.dp(32)))

        // App Branding
        Text(
            text = "DeferIT",
            color = Color.White,
            fontSize = s.sp(56),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.alpha(textAlpha.value)
        )

        Spacer(modifier = Modifier.weight(1f))

        // Navigate to Sign In
        Button(
            onClick = onAlreadyHaveAccount,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52))
                .alpha(buttonsAlpha.value),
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

        Spacer(modifier = Modifier.height(s.dp(12)))

        // Navigate to Sign Up
        Text(
            text = "Create an account",
            color = Color.White,
            fontSize = s.sp(15),
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable { onGetStarted() }
                .alpha(buttonsAlpha.value)
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun LoginScreenPreview() {
    val s = rememberScale()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(40))
            .padding(bottom = s.dp(60)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))

        Image(
            painter = painterResource(id = R.drawable.logo_deferit),
            contentDescription = "DeferIT Logo",
            modifier = Modifier.size(s.dp(220)),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.height(s.dp(32)))

        Text(
            text = "DeferIT",
            color = Color.White,
            fontSize = s.sp(56),
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA1F4))
        ) {
            Text("Sign In", fontSize = s.sp(24), fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(modifier = Modifier.height(s.dp(12)))

        Text(
            text = "Create an account",
            color = Color.White,
            fontSize = s.sp(15),
            fontWeight = FontWeight.Bold
        )
    }
}