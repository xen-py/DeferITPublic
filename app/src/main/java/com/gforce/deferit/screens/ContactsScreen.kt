// ContactsScreen.kt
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.database.User
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database

/**
 * Screen displaying a searchable list of all registered users to start a new chat.
 *
 * This screen provides:
 * - A real-time list of users from the `users` node in Firebase.
 * - A search bar to filter contacts by name, username, or email.
 * - Auto-resolution of display names (First + Last or Username).
 * - Navigation to a chat screen when a contact is selected.
 *
 * @param currentUserId The ID of the authenticated user (to exclude themselves from the list).
 * @param onBack Callback to return to the [ConversationListScreen].
 * @param onSelectContact Callback triggered when a user is chosen for a new chat.
 */
@Composable
fun ContactsScreen(
    modifier: Modifier = Modifier,
    currentUserId: String = "",
    onBack: () -> Unit = {},
    onSelectContact: (String, String) -> Unit = { _, _ -> }
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        ContactsContent(
            users = listOf(
                UserWithId("u1", User(username = "prof_smith", email = "smith@macewan.ca", first = "Prof.", last = "Smith")),
                UserWithId("u2", User(username = "mike_chen", email = "mike@macewan.ca", first = "Mike", last = "Chen")),
                UserWithId("u3", User(username = "admin1", email = "admin@macewan.ca", first = "Admin", last = "System")),
                UserWithId("u4", User(username = "sarah_j", email = "sarah@macewan.ca", first = "Sarah", last = "Johnson"))
            ),
            isLoading = false,
            currentUserId = currentUserId,
            onBack = onBack,
            onSelectContact = onSelectContact,
            modifier = modifier
        )
        return
    }

    val database = Firebase.database.reference.child("users")
    var users by remember { mutableStateOf<List<UserWithId>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch all users except the current one
    LaunchedEffect(Unit) {
        database.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val loadedUsers = mutableListOf<UserWithId>()
                for (child in snapshot.children) {
                    val user = child.getValue(User::class.java)
                    val uuid = child.child("uuid").getValue(String::class.java) ?: ""
                    if (user != null && uuid.isNotEmpty() && uuid != currentUserId) {
                        loadedUsers.add(UserWithId(child.key ?: "", user, uuid))
                    }
                }
                users = loadedUsers
                isLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        })
    }

    ContactsContent(
        users = users,
        isLoading = isLoading,
        currentUserId = currentUserId,
        onBack = onBack,
        onSelectContact = onSelectContact,
        modifier = modifier
    )
}

/**
 * Stateless content for the Contacts screen.
 *
 * @param users The list of available contacts.
 * @param isLoading Boolean loading state.
 */
@Composable
fun ContactsContent(
    users: List<UserWithId>,
    isLoading: Boolean,
    currentUserId: String,
    onBack: () -> Unit,
    onSelectContact: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
    var searchQuery by remember { mutableStateOf("") }

    val filteredUsers = if (searchQuery.isBlank()) {
        users
    } else {
        users.filter {
            val u = it.user
            (u.username ?: "").contains(searchQuery, ignoreCase = true) ||
                    (u.email ?: "").contains(searchQuery, ignoreCase = true) ||
                    (u.first ?: "").contains(searchQuery, ignoreCase = true) ||
                    (u.last ?: "").contains(searchQuery, ignoreCase = true)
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
                    text = "New Message",
                    color = Color.White,
                    fontSize = s.sp(22),
                    fontWeight = FontWeight.Bold
                )
            }

            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search contacts", fontSize = s.sp(13)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(s.dp(20))
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = s.dp(16), vertical = s.dp(12))
                    .height(s.dp(48)),
                shape = RoundedCornerShape(s.dp(12)),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color(0xFF2A2A2A),
                    focusedBorderColor = Color(0xFF1FA1F4),
                    unfocusedContainerColor = Color(0xFF1E1E1E),
                    focusedContainerColor = Color(0xFF1E1E1E),
                    unfocusedPlaceholderColor = Color.Gray,
                    focusedPlaceholderColor = Color.Gray,
                    unfocusedTextColor = Color.White,
                    focusedTextColor = Color.White
                ),
                singleLine = true,
                textStyle = TextStyle(fontSize = s.sp(13))
            )

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF1FA1F4))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredUsers) { userWithId ->
                        val displayName = buildString {
                            val first = userWithId.user.first ?: ""
                            val last = userWithId.user.last ?: ""
                            if (first.isNotBlank() || last.isNotBlank()) {
                                append("$first $last".trim())
                            } else {
                                append(userWithId.user.username ?: "Unknown")
                            }
                        }

                        val chatName = userWithId.user.username ?: displayName

                        ContactItem(
                            name = displayName,
                            email = userWithId.user.email ?: "",
                            onClick = {
                                onSelectContact(userWithId.firebaseUid, chatName)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual row item for a contact in the list.
 *
 * @param name The contact's display name.
 * @param email The contact's email address.
 * @param onClick Callback when the contact is tapped.
 */
@Composable
fun ContactItem(
    name: String,
    email: String,
    onClick: () -> Unit
) {
    val s = rememberScale()
    val accentColor = Color(0xFF1FA1F4) // Use a consistent primary color now that roles are gone

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = s.dp(16), vertical = s.dp(10)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(s.dp(44))
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(s.dp(24))
            )
        }

        Spacer(modifier = Modifier.width(s.dp(12)))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = s.sp(14),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = email,
                color = Color.Gray,
                fontSize = s.sp(11),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ContactsScreenPreview() {
    val s = rememberScale()
    ContactsScreen()
}