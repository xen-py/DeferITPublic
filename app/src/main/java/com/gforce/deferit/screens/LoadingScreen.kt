package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomAppBar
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
 * A simple splash/loading screen displayed while the app is performing initial
 * setup or checking for an active user session.
 * 
 * Features:
 * - Displays the DeferIT logo.
 * - Shows a "Loading" title and a "Just a moment..." subtitle.
 * 
 * @param modifier Modifier for the root layout.
 * @param onTryAgain Optional callback for retrying a failed loading operation.
 */
@Composable
fun LoadingScreen(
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
            contentScale = ContentScale.Fit,

        )

        Spacer(modifier = Modifier.height(s.dp(150)))

        // App Name
        Text(
            text = "Loading",
            color = Color.White,
            fontSize = s.sp(45),
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(s.dp(20)))

        Text(
            text = "Just a moment...",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = s.sp(16),
            fontWeight = FontWeight.Normal,
            modifier = Modifier.padding(top = s.dp(8))
        )

        BottomAppBar(
            containerColor = Color.Transparent,
            contentColor = Color.White
        ){

        }


    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun LoadingScreenPreview() {
    val s = rememberScale()
    LoadingScreen()
}
