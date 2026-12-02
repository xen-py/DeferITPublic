package com.gforce.deferit.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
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
 * Screen displayed to the user after a successful password update.
 * 
 * This screen provides visual confirmation (a checkmark icon) that the password
 * reset or update process was successful and provides a button to navigate
 * back to the login screen.
 * 
 * @param modifier Modifier for the root layout.
 * @param onLogin Callback to navigate the user to the [SignInScreen].
 */
@Composable
fun PasswordUpdatedScreen(
    modifier: Modifier = Modifier,
    onLogin: () -> Unit = {}
) {
    val s = rememberScale()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(horizontal = s.dp(32)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(s.dp(40)))

        // Branding header
        Row(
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

        // Success Heading
        Text(
            text = "Password Updated!",
            color = Color.White,
            fontSize = s.sp(32),
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(s.dp(32)))

        // Visual checkmark indicator
        Box(
            modifier = Modifier
                .size(s.dp(150))
                .background(
                    color = Color(0xFF1FA1F4),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Success",
                tint = Color.Black,
                modifier = Modifier.size(s.dp(90))
            )
        }

        Spacer(modifier = Modifier.height(s.dp(32)))

        // Navigation back to Login
        Button(
            onClick = onLogin,
            modifier = Modifier
                .fillMaxWidth()
                .height(s.dp(52)),
            shape = RoundedCornerShape(s.dp(60)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1FA1F4)
            )
        ) {
            Text(
                text = "Login",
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
fun PasswordUpdatedScreenPreview() {
    val s = rememberScale()
    PasswordUpdatedScreen()
}