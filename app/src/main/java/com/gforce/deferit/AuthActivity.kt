package com.gforce.deferit

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.gforce.deferit.screens.FailedLoginScreen
import com.gforce.deferit.screens.LoadingScreen
import com.gforce.deferit.ui.theme.GForceDeferITTheme
import com.gforce.deferit.viewmodel.AuthViewModel

/**
 * Test documentation for Dokka.
 */
class AuthActivity : AppCompatActivity() {

    private val authViewModel: AuthViewModel by viewModels()


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val intentData = intent?.data?.toString()
            val authenticated by authViewModel.authenticated.collectAsState()
            val loading by authViewModel.loading.collectAsState()
            val error by authViewModel.error.collectAsState()

            LaunchedEffect(intentData) {
                if (intentData != null) {
                    authViewModel.signInWithEmailLink(intentData)
                }
            }

            GForceDeferITTheme {
                when {
                    loading -> {
                        LoadingScreen()
                    }
                    authenticated -> {
                        LaunchedEffect(Unit) {
                            val intent = Intent(this@AuthActivity, MainActivity::class.java)
                            startActivity(intent)
                            finish()
                        }
                    }
                    error != null -> {
                        FailedLoginScreen(onTryAgain = { finish() })
                    }
                    else -> {
                        // If we don't have intent data or haven't started yet
                        if (intentData == null) {
                            LaunchedEffect(Unit) {
                                val intent = Intent(this@AuthActivity, MainActivity::class.java)
                                startActivity(intent)
                                finish()
                            }
                        } else {
                            LoadingScreen()
                        }
                    }
                }
            }
        }
    }
}
