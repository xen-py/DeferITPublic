// ConversationListScreen.kt
package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.MessageDatabase
import java.text.SimpleDateFormat
import java.util.*

/**
 * Screen displaying a list of all active chat conversations for the current user.
 * 
 * This screen provides:
 * - A scrollable list of conversations with summary info (last message, timestamp).
 * - Visual indicators for unread messages.
 * - Navigation to individual chat screens.
 * - A floating action button to start a new conversation.
 * 
 * @param currentUserId The ID of the authenticated user.
 * @param onBack Callback to return to the previous dashboard.
 * @param onOpenChat Callback to open a specific conversation thread.
 * @param onNewMessage Callback to open the contacts list for a new chat.
 */
@Composable
fun ConversationListScreen(
    modifier: Modifier = Modifier,
    currentUserId: String = "",
    onBack: () -> Unit = {},
    onOpenChat: (String, String) -> Unit = { _, _ -> },
    onNewMessage: () -> Unit = {}
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        ConversationListContent(
            conversations = listOf(
                mapOf("otherUserName" to "Prof. Smith", "otherUserId" to "u1", "lastMessage" to "Your deferral has been approved", "lastTimestamp" to System.currentTimeMillis(), "unreadCount" to 2L, "lastSenderId" to "u1"),
                mapOf("otherUserName" to "Mike Chen", "otherUserId" to "u2", "lastMessage" to "Room 201 is confirmed for tomorrow", "lastTimestamp" to System.currentTimeMillis() - 3600000, "unreadCount" to 0L, "lastSenderId" to "me"),
                mapOf("otherUserName" to "Admin System", "otherUserId" to "u3", "lastMessage" to "Please update your availability", "lastTimestamp" to System.currentTimeMillis() - 86400000, "unreadCount" to 1L, "lastSenderId" to "u3")
            ),
            isLoading = false,
            currentUserId = "me",
            onBack = onBack,
            onOpenChat = onOpenChat,
            onNewMessage = onNewMessage,
            modifier = modifier
        )
        return
    }

    val messageDb = remember { MessageDatabase() }
    var conversations by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Subscribe to real-time conversation updates
    LaunchedEffect(currentUserId) {
        if (currentUserId.isNotEmpty()) {
            messageDb.getConversations(currentUserId) { result ->
                conversations = result
                isLoading = false
            }
        } else {
            isLoading = false
        }
    }

    ConversationListContent(
        conversations = conversations,
        isLoading = isLoading,
        currentUserId = currentUserId,
        onBack = onBack,
        onOpenChat = onOpenChat,
        onNewMessage = onNewMessage,
        modifier = modifier
    )
}

/**
 * Stateless content for the Conversation List screen.
 * 
 * @param conversations List of conversation metadata maps.
 * @param isLoading Boolean loading state.
 */
@Composable
fun ConversationListContent(
    conversations: List<Map<String, Any>>,
    isLoading: Boolean,
    currentUserId: String = "",
    onBack: () -> Unit,
    onOpenChat: (String, String) -> Unit,
    onNewMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
    Scaffold(
        containerColor = Color(0xFF121212),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewMessage,
                containerColor = Color(0xFF1FA1F4),
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Filled.Create,
                    contentDescription = "New message"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E1E))
                    .padding(horizontal = s.dp(8), vertical = s.dp(16)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(4)))
                Text(
                    text = "Messages",
                    color = Color.White,
                    fontSize = s.sp(22),
                    fontWeight = FontWeight.Bold
                )
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF1FA1F4))
                }
            } else if (conversations.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No conversations yet",
                            color = Color.Gray,
                            fontSize = s.sp(16)
                        )
                        Spacer(modifier = Modifier.height(s.dp(8)))
                        Text(
                            text = "Tap + to start a new message",
                            color = Color.Gray,
                            fontSize = s.sp(12)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = s.dp(8))
                ) {
                    items(conversations) { conversation ->
                        val unreadCount = (conversation["unreadCount"] as? Long)?.toInt() ?: 0
                        val lastSenderId = conversation["lastSenderId"] as? String ?: ""
                        ConversationItem(
                            name = (conversation["otherUserName"] as? String) ?: "Unknown",
                            lastMessage = (conversation["lastMessage"] as? String) ?: "",
                            timestamp = conversation["lastTimestamp"] as? Long ?: 0L,
                            unreadCount = unreadCount,
                            isLastMessageMine = lastSenderId == currentUserId,
                            onClick = {
                                val otherId = (conversation["otherUserId"] as? String) ?: ""
                                val otherName = (conversation["otherUserName"] as? String) ?: ""
                                onOpenChat(otherId, otherName)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual row item in the conversation list.
 * 
 * Displays the contact's name, the snippet of the last message, and a timestamp.
 * Highlights the text if there are unread messages from the other user.
 * 
 * @param name Name of the other participant.
 * @param lastMessage Snippet of the most recent message.
 * @param timestamp Time of the last message.
 * @param unreadCount Number of unread messages.
 * @param isLastMessageMine Boolean indicating if the current user sent the last message.
 * @param onClick Triggered when the conversation row is tapped.
 */
@Composable
fun ConversationItem(
    name: String,
    lastMessage: String,
    timestamp: Long,
    unreadCount: Int = 0,
    isLastMessageMine: Boolean = false,
    onClick: () -> Unit
) {
    val s = rememberScale()
    val hasUnread = unreadCount > 0 && !isLastMessageMine
    val timeText = remember(timestamp) {
        if (timestamp == 0L) return@remember ""
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        when {
            diff < 60000 -> "Just now"
            diff < 3600000 -> "${diff / 60000}m ago"
            diff < 86400000 -> "${diff / 3600000}h ago"
            else -> {
                val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
                sdf.format(Date(timestamp))
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = s.dp(16), vertical = s.dp(12)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar with unread indicator
        Box {
            Box(
                modifier = Modifier
                    .size(s.dp(48))
                    .clip(CircleShape)
                    .background(
                        if (hasUnread) Color(0xFF1FA1F4).copy(alpha = 0.3f)
                        else Color(0xFF1FA1F4).copy(alpha = 0.2f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = Color(0xFF1FA1F4),
                    modifier = Modifier.size(s.dp(28))
                )
            }
            if (hasUnread) {
                Box(
                    modifier = Modifier
                        .size(s.dp(14))
                        .clip(CircleShape)
                        .background(Color(0xFF1FA1F4))
                        .align(Alignment.TopEnd),
                    contentAlignment = Alignment.Center
                ) {
                    if (unreadCount <= 9) {
                        Text(
                            text = unreadCount.toString(),
                            color = Color.White,
                            fontSize = s.sp(8),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(s.dp(12)))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = name,
                    color = Color.White,
                    fontSize = s.sp(15),
                    fontWeight = if (hasUnread) FontWeight.ExtraBold else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = timeText,
                    color = if (hasUnread) Color(0xFF1FA1F4) else Color.Gray,
                    fontSize = s.sp(11),
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal
                )
            }
            Spacer(modifier = Modifier.height(s.dp(4)))
            Text(
                text = lastMessage,
                color = if (hasUnread) Color.White else Color.Gray,
                fontSize = s.sp(13),
                fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    HorizontalDivider(
        modifier = Modifier.padding(start = s.dp(76)),
        color = Color(0xFF2A2A2A),
        thickness = 0.5.dp
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ConversationListScreenPreview() {
    val s = rememberScale()
    ConversationListScreen()
}