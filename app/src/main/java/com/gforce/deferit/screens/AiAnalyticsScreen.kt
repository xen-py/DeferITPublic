// AiAnalyticsScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.AiAnalyticsService
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.DeferralRequest
import kotlinx.coroutines.launch

/**
 * Screen providing AI-powered analytics and insights into deferral trends.
 *
 * This screen leverages the [AiAnalyticsService] (powered by Gemini) to analyze
 * all deferral requests in the system. It provides an automated summary of trends
 * and an interactive chat interface for administrators to ask specific questions
 * about the data.
 *
 * Features:
 * - Real-time listener for all deferral requests via [Database].
 * - Automated trend analysis and anomaly detection.
 * - Interactive Q&A chat with the AI model.
 * - Manual refresh capability to re-trigger analysis on the latest data.
 *
 * @param modifier Modifier for the root layout.
 * @param onBack Callback to return to the previous screen.
 */
@Composable
fun AiAnalyticsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        AiAnalyticsContent(
            analysisText = "**Trend Summary**\n• Medical deferrals make up 50% of all requests\n• CMPT 395 has the highest deferral rate\n\n**Anomaly Detection**\n• Sarah Johnson has 2 deferrals — monitor for patterns\n\n**Recommendations**\n• Consider adding more exam sessions for CMPT 395\n• Review medical deferral verification process",
            isAnalyzing = false,
            chatMessages = emptyList(),
            isChatLoading = false,
            onBack = onBack,
            onRefresh = {},
            onSendQuestion = {},
            modifier = modifier
        )
        return
    }

    val aiService = remember { AiAnalyticsService() }
    var requests by remember { mutableStateOf<List<DeferralRequest>>(emptyList()) }
    var analysisText by remember { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(true) }
    var chatMessages by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isChatLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Listen for live updates to deferral requests and trigger initial analysis
    DisposableEffect(Unit) {
        Database.listenToAllDeferralRequests { result ->
            requests = result
            if (isAnalyzing) {
                scope.launch {
                    analysisText = aiService.analyzeDefferals(result)
                    isAnalyzing = false
                }
            }
        }
        onDispose { }
    }

    AiAnalyticsContent(
        analysisText = analysisText,
        isAnalyzing = isAnalyzing,
        chatMessages = chatMessages,
        isChatLoading = isChatLoading,
        onBack = onBack,
        onRefresh = {
            isAnalyzing = true
            scope.launch {
                analysisText = aiService.analyzeDefferals(requests)
                isAnalyzing = false
            }
        },
        onSendQuestion = { question ->
            chatMessages = chatMessages + Pair("user", question)
            isChatLoading = true
            scope.launch {
                val answer = aiService.answerQuestion(question, requests)
                chatMessages = chatMessages + Pair("ai", answer)
                isChatLoading = false
            }
        },
        modifier = modifier
    )
}

/**
 * Stateless content of the AI Analytics Screen.
 *
 * Renders the top bar, the generated analysis card, and the interactive Q&A chat interface.
 */
@Composable
fun AiAnalyticsContent(
    analysisText: String,
    isAnalyzing: Boolean,
    chatMessages: List<Pair<String, String>>,
    isChatLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendQuestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
    var questionText by remember { mutableStateOf("") }

    Scaffold(containerColor = Color(0xFF121212)) { innerPadding ->
        Column(modifier = modifier.fillMaxSize().padding(innerPadding)) {

            // Header Section
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E1E)).padding(horizontal = s.dp(8), vertical = s.dp(12)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(s.dp(4)))
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(s.dp(24)))
                Spacer(modifier = Modifier.width(s.dp(8)))
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Analytics", color = Color.White, fontSize = s.sp(20), fontWeight = FontWeight.Bold)
                    Text("Powered by Gemini", color = Color.Gray, fontSize = s.sp(11))
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = Color(0xFF1FA1F4))
                }
            }

            // Analysis Results and Chat History
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = s.dp(16)),
                contentPadding = PaddingValues(vertical = s.dp(16)),
                verticalArrangement = Arrangement.spacedBy(s.dp(12))
            ) {
                // Primary Analysis Card
                item {
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(s.dp(16))).background(Color(0xFF1E1E1E)).padding(s.dp(16))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(s.dp(20)))
                            Spacer(modifier = Modifier.width(s.dp(8)))
                            Text("Deferral Analysis", color = Color.White, fontSize = s.sp(16), fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(s.dp(12)))
                        if (isAnalyzing) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color(0xFFFFC107), modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                                Spacer(modifier = Modifier.height(s.dp(8)))
                                Text("Analyzing deferral data...", color = Color.Gray, fontSize = s.sp(12))
                            }
                        } else {
                            Text(analysisText, color = Color.White, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    }
                }

                // Chat Section Header
                item {
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.height(1.dp).weight(1f).background(Color(0xFF2A2A2A)))
                        Text("  Ask AI a question  ", color = Color.Gray, fontSize = s.sp(11))
                        Box(modifier = Modifier.height(1.dp).weight(1f).background(Color(0xFF2A2A2A)))
                    }
                }

                // Individual Chat Bubbles
                chatMessages.forEach { (sender, message) ->
                    item {
                        if (sender == "user") {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                                Box(modifier = Modifier.widthIn(max = s.dp(280)).clip(RoundedCornerShape(s.dp(16), s.dp(16), s.dp(4), s.dp(16))).background(Color(0xFF1FA1F4)).padding(s.dp(12))) {
                                    Text(message, color = Color.White, fontSize = s.sp(13))
                                }
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                Box(modifier = Modifier.size(s.dp(28)).clip(CircleShape).background(Color(0xFFFFC107).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(s.dp(16)))
                                }
                                Spacer(modifier = Modifier.width(s.dp(8)))
                                Box(modifier = Modifier.widthIn(max = s.dp(280)).clip(RoundedCornerShape(s.dp(16), s.dp(16), s.dp(16), s.dp(4))).background(Color(0xFF2A2A2A)).padding(s.dp(12))) {
                                    Text(message, color = Color.White, fontSize = 13.sp, lineHeight = 20.sp)
                                }
                            }
                        }
                    }
                }

                // AI "Thinking" state
                if (isChatLoading) {
                    item {
                        Row {
                            Box(modifier = Modifier.size(s.dp(28)).clip(CircleShape).background(Color(0xFFFFC107).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(s.dp(16)))
                            }
                            Spacer(modifier = Modifier.width(s.dp(8)))
                            Box(modifier = Modifier.clip(RoundedCornerShape(s.dp(16))).background(Color(0xFF2A2A2A)).padding(s.dp(12))) {
                                Text("Thinking...", color = Color.Gray, fontSize = s.sp(13))
                            }
                        }
                    }
                }
            }

            // Question Input Area
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E1E)).padding(horizontal = s.dp(12), vertical = s.dp(10)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    placeholder = { Text("Ask about your deferral data...", fontSize = s.sp(12)) },
                    modifier = Modifier.weight(1f).heightIn(min = s.dp(44), max = s.dp(100)),
                    shape = RoundedCornerShape(s.dp(24)),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFF2A2A2A),
                        focusedBorderColor = Color(0xFFFFC107),
                        unfocusedContainerColor = Color(0xFF2A2A2A),
                        focusedContainerColor = Color(0xFF2A2A2A),
                        unfocusedPlaceholderColor = Color.Gray,
                        focusedPlaceholderColor = Color.Gray,
                        unfocusedTextColor = Color.White,
                        focusedTextColor = Color.White
                    ),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.width(s.dp(8)))
                IconButton(
                    onClick = {
                        if (questionText.isNotBlank() && !isChatLoading) {
                            onSendQuestion(questionText.trim())
                            questionText = ""
                        }
                    },
                    modifier = Modifier.size(s.dp(44)).clip(CircleShape).background(if (questionText.isNotBlank()) Color(0xFFFFC107) else Color(0xFF2A2A2A))
                ) {
                    Icon(Icons.Filled.Send, contentDescription = "Send", tint = if (questionText.isNotBlank()) Color.Black else Color.Gray, modifier = Modifier.size(s.dp(20)))
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun AiAnalyticsScreenPreview() {
    val s = rememberScale()
    AiAnalyticsScreen()
}
