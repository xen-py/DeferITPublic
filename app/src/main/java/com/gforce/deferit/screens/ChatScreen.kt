// ChatScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.Person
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
import com.gforce.deferit.database.MessageDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * A real-time messaging screen allowing users (Students, Faculty, Admin) to communicate.
 *
 * This screen handles:
 * - Fetching and displaying a live list of messages between two users.
 * - Marking conversations as read when the chat is opened.
 * - Sending new text messages with sender/receiver details and timestamps.
 * - Automatic scrolling to the latest message.
 *
 * @param currentUserId The ID of the authenticated user.
 * @param currentUserName The display name of the authenticated user.
 * @param otherUserId The ID of the contact the user is chatting with.
 * @param otherUserName The display name of the contact.
 * @param onBack Callback to return to the previous screen (Conversation List or Contacts).
 */
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    currentUserId: String = "",
    currentUserName: String = "",
    otherUserId: String = "",
    otherUserName: String = "",
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        ChatContent(
            messages = listOf(
                mapOf("senderId" to "other", "senderName" to "Prof. Smith", "text" to "Hi, I received your deferral request", "timestamp" to System.currentTimeMillis() - 120000),
                mapOf("senderId" to "me", "senderName" to "Me", "text" to "Thank you! I attached the medical note", "timestamp" to System.currentTimeMillis() - 60000),
                mapOf("senderId" to "other", "senderName" to "Prof. Smith", "text" to "I've approved your deferral. The new exam date will be Feb 20th.", "timestamp" to System.currentTimeMillis())
            ),
            currentUserId = "me",
            otherUserName = "Prof. Smith",
            onBack = onBack,
            onSend = {},
            modifier = modifier
        )
        return
    }

    val messageDb = remember { MessageDatabase() }
    var messages by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    LaunchedEffect(currentUserId, otherUserId) {
        if (currentUserId.isNotEmpty() && otherUserId.isNotEmpty()) {
            // Mark conversation as read when opening the chat
            messageDb.markAsRead(currentUserId, otherUserId)
            // Subscribe to real-time message updates
            messageDb.getMessages(currentUserId, otherUserId) { result ->
                messages = result
            }
        }
    }

    ChatContent(
        messages = messages,
        currentUserId = currentUserId,
        otherUserName = otherUserName,
        onBack = onBack,
        onSend = { text ->
            messageDb.sendMessage(
                senderId = currentUserId,
                senderName = currentUserName,
                receiverId = otherUserId,
                receiverName = otherUserName,
                text = text
            ) { /* sent */ }
        },
        modifier = modifier
    )
}

/**
 * Stateless content of the Chat Screen.
 *
 * Renders the top bar, the list of [MessageBubble]s, and the text input field.
 */
@Composable
fun ChatContent(
    messages: List<Map<String, Any>>,
    currentUserId: String,
    otherUserName: String,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
    var messageText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Auto scroll to bottom when new messages arrive
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header with User Info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E1E))
                    .padding(horizontal = s.dp(8), vertical = s.dp(12)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(8)))
                Box(
                    modifier = Modifier
                        .size(s.dp(36))
                        .clip(CircleShape)
                        .background(Color(0xFF1FA1F4).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = Color(0xFF1FA1F4),
                        modifier = Modifier.size(s.dp(20))
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(10)))
                Text(
                    text = otherUserName,
                    color = Color.White,
                    fontSize = s.sp(17),
                    fontWeight = FontWeight.Bold
                )
            }

            // Real-time Message List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = s.dp(12)),
                state = listState,
                contentPadding = PaddingValues(vertical = s.dp(12)),
                verticalArrangement = Arrangement.spacedBy(s.dp(6))
            ) {
                items(messages) { message ->
                    val isMine = (message["senderId"] as? String) == currentUserId
                    val text = (message["text"] as? String) ?: ""
                    val timestamp = message["timestamp"] as? Long ?: 0L

                    MessageBubble(
                        text = text,
                        timestamp = timestamp,
                        isMine = isMine
                    )
                }
            }

            // Message Input Field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E1E))
                    .padding(horizontal = s.dp(12), vertical = s.dp(10)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = { Text("Type a message...", fontSize = s.sp(13)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = s.dp(44), max = s.dp(120)),
                    shape = RoundedCornerShape(s.dp(24)),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(0xFF2A2A2A),
                        focusedBorderColor = Color(0xFF1FA1F4),
                        unfocusedContainerColor = Color(0xFF2A2A2A),
                        focusedContainerColor = Color(0xFF2A2A2A),
                        unfocusedPlaceholderColor = Color.Gray,
                        focusedPlaceholderColor = Color.Gray,
                        unfocusedTextColor = Color.White,
                        focusedTextColor = Color.White
                    ),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.width(s.dp(8)))

                IconButton(
                    onClick = {
                        if (messageText.isNotBlank()) {
                            onSend(messageText.trim())
                            messageText = ""
                        }
                    },
                    modifier = Modifier
                        .size(s.dp(44))
                        .clip(CircleShape)
                        .background(
                            if (messageText.isNotBlank()) Color(0xFF1FA1F4)
                            else Color(0xFF2A2A2A)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Send,
                        contentDescription = "Send",
                        tint = if (messageText.isNotBlank()) Color.White else Color.Gray,
                        modifier = Modifier.size(s.dp(20))
                    )
                }
            }
        }
    }
}

/**
 * Individual chat bubble.
 *
 * @param text The message content.
 * @param timestamp Time of sending (in milliseconds).
 * @param isMine Boolean indicating if the message was sent by the current user.
 */
@Composable
fun MessageBubble(
    text: String,
    timestamp: Long,
    isMine: Boolean
) {
    val s = rememberScale()
    val timeText = remember(timestamp) {
        if (timestamp == 0L) return@remember ""
        val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
        sdf.format(Date(timestamp))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = s.dp(280))
                .clip(
                    RoundedCornerShape(
                        topStart = s.dp(16),
                        topEnd = s.dp(16),
                        bottomStart = if (isMine) s.dp(16) else s.dp(4),
                        bottomEnd = if (isMine) s.dp(4) else s.dp(16)
                    )
                )
                .background(
                    if (isMine) Color(0xFF1FA1F4) else Color(0xFF2A2A2A)
                )
                .padding(horizontal = s.dp(14), vertical = s.dp(10))
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = s.sp(14),
                lineHeight = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = timeText,
            color = Color.Gray,
            fontSize = s.sp(9),
            modifier = Modifier.padding(horizontal = s.dp(4))
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ChatScreenPreview() {
    val s = rememberScale()
    ChatScreen()
}
