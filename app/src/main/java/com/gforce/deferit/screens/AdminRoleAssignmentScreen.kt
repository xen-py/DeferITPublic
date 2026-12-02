// AdminRoleAssignmentScreen.kt
package com.gforce.deferit.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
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
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.User
import com.gforce.deferit.viewmodel.AuthViewModel
import com.google.firebase.Firebase
import com.google.firebase.database.database
import com.google.firebase.functions.functions
import kotlinx.coroutines.delay

/**
 * Data wrapper for a user and their associated metadata for role assignment.
 *
 * @property id The internal database key for the user.
 * @property user The full [User] object.
 * @property firebaseUid The Firebase Authentication UID.
 * @property cloudRole The current role assigned to the user in Firebase Custom Claims.
 */
data class UserWithId(
    val id: String,
    val user: User,

    val firebaseUid: String = "",
    val cloudRole: String? = null
)

/**
 * Screen used by Administrators to change the access levels (roles) of other users.
 *
 * This screen performs the following:
 * 1. Fetches a list of all users from the Realtime Database.
 * 2. Fetches the current role for each user from Firebase Cloud Functions (Custom Claims).
 * 3. Provides a search interface to find specific users by name, username, or email.
 * 4. Allows admins to update a user's role via a dropdown menu.
 * 5. Updates both the database role and the custom claims via a Cloud Function call.
 *
 * @param application The application context.
 * @param authVM The [AuthViewModel] used for authentication-related logic.
 * @param onBack Callback to return to the admin dashboard.
 */
@Composable
fun AdminRoleAssignmentScreen(
    modifier: Modifier = Modifier,
    application: Application,
    authVM: AuthViewModel = AuthViewModel(application),
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    if (LocalInspectionMode.current) {
        val previewUsers = listOf(
            UserWithId("1", User("jdoe", "pass", "jdoe@example.com", "John", "Doe"), "uid1", "student"),
            UserWithId("2", User("asmith", "pass", "asmith@example.com", "Alice", "Smith"), "uid2", "faculty"),
            UserWithId("4", User("admin_user", "pass", "admin@example.com", "Admin", "System"), "uid4", "admin")
        )
        AdminRoleAssignmentScreenContent(
            users = previewUsers,
            isLoading = false,
            searchQuery = "",
            onSearchQueryChange = {},
            showSuccessFor = null,
            onBack = onBack,
            onRoleChange = { _, _ -> },
            modifier = modifier
        )
        return
    }

    var users by remember { mutableStateOf<List<UserWithId>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showSuccessFor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showSuccessFor) {
        if (showSuccessFor != null) {
            delay(2000)
            showSuccessFor = null
        }
    }

    // Load users from Firebase - Capture actual database keys to prevent malformed records
    LaunchedEffect(Unit) {
        Firebase.database.reference.child("users").get().addOnSuccessListener { snapshot ->
            val loadedUsers = snapshot.children.mapNotNull { child ->
                val user = child.getValue(User::class.java)
                if (user != null && (user.email != null || user.username != null)) {
                    UserWithId(child.key ?: "", user, user.uuid ?: "")
                } else null
            }
            users = loadedUsers
            isLoading = false

            // Fetch real roles from Cloud Functions
            loadedUsers.forEach { userWithId ->
                val email = userWithId.user.email ?: return@forEach
                Firebase.functions("us-central1")
                    .getHttpsCallable("getUserRole")
                    .call(mapOf("email" to email))
                    .addOnSuccessListener { result ->
                        val data = result.data as? Map<*, *>
                        val fetchedRole = data?.get("role") as? String
                        if (fetchedRole != null) {
                            users = users.map {
                                if (it.id == userWithId.id) it.copy(cloudRole = fetchedRole) else it
                            }
                        }
                    }
            }
        }.addOnFailureListener { isLoading = false }
    }

    AdminRoleAssignmentScreenContent(
        users = users,
        isLoading = isLoading,
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        showSuccessFor = showSuccessFor,
        onBack = onBack,
        onRoleChange = { userId, newRole ->
            val userEmail = users.find { it.id == userId }?.user?.email ?: return@AdminRoleAssignmentScreenContent

            val data = hashMapOf(
                "email" to userEmail,
                "role" to newRole.lowercase()
            )

            // Trigger the cloud function to update custom claims
            Firebase.functions("us-central1")
                .getHttpsCallable("setUserRole")
                .call(data)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        // Sync the change back to the Realtime Database
                        Firebase.database.reference
                            .child("users")
                            .child(userId)
                            .child("role")
                            .setValue(newRole)
                            .addOnSuccessListener {
                                showSuccessFor = userId
                                users = users.map {
                                    if (it.id == userId) it.copy(cloudRole = newRole.lowercase()) else it
                                }
                            }
                    } else {
                        task.exception?.printStackTrace()
                    }
                }
        },
        modifier = modifier
    )
}

/**
 * Stateless content for the Admin Role Assignment screen.
 */
@Composable
fun AdminRoleAssignmentScreenContent(
    users: List<UserWithId>,
    isLoading: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    showSuccessFor: String?,
    onBack: () -> Unit,
    onRoleChange: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = rememberScale()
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

    val studentCount = users.count { (it.cloudRole ?: "student").equals("student", ignoreCase = true) }
    val facultyCount = users.count { (it.cloudRole ?: "").equals("faculty", ignoreCase = true) }
    val adminCount = users.count { (it.cloudRole ?: "").equals("admin", ignoreCase = true) }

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
                    .padding(horizontal = s.dp(8), vertical = s.dp(12)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(s.dp(4)))
                Column {
                    Text(text = "Role Assignment", color = Color.White, fontSize = s.sp(20), fontWeight = FontWeight.Bold)
                    Text(text = "${users.size} users total", color = Color.Gray, fontSize = s.sp(12))
                }
            }

            // Summary Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E1E))
                    .padding(horizontal = s.dp(16), vertical = s.dp(8)),
                horizontalArrangement = Arrangement.spacedBy(s.dp(8))
            ) {
                RoleCountChip("Student", studentCount, Color(0xFF1FA1F4), Modifier.weight(1f))
                RoleCountChip("Faculty", facultyCount, Color(0xFF4CAF50), Modifier.weight(1f))
                RoleCountChip("Admin", adminCount, Color(0xFFF44336), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(s.dp(12)))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { onSearchQueryChange(it) },
                placeholder = { Text("Search by name, username, or email", fontSize = s.sp(12)) },
                leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(s.dp(20))) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = s.dp(16)),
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
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = s.sp(12))
            )

            Spacer(modifier = Modifier.height(s.dp(12)))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF1FA1F4)) }
            } else if (filteredUsers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text = "No results found", color = Color.Gray, fontSize = s.sp(14)) }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = s.dp(16), vertical = s.dp(4))) {
                    items(filteredUsers) { userWithId ->
                        UserRoleCard(
                            userWithId = userWithId,
                            showSuccess = showSuccessFor == userWithId.id,
                            onRoleChange = { newRole -> onRoleChange(userWithId.id, newRole) }
                        )
                        Spacer(modifier = Modifier.height(s.dp(8)))
                    }
                }
            }
        }
    }
}

/** Chip component showing the total count of users in a specific role. */
@Composable
fun RoleCountChip(role: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    val s = rememberScale()
    Column(
        modifier = modifier.clip(RoundedCornerShape(s.dp(8))).background(color.copy(alpha = 0.1f)).padding(s.dp(8)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = count.toString(), color = color, fontSize = s.sp(18), fontWeight = FontWeight.Bold)
        Text(text = role, color = color, fontSize = s.sp(9))
    }
}

/** Card for a single user, showing their info and a dropdown to change their role. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserRoleCard(userWithId: UserWithId, showSuccess: Boolean = false, onRoleChange: (String) -> Unit) {
    val s = rememberScale()
    val user = userWithId.user
    val currentRole = userWithId.cloudRole ?: "student"
    var dropdownExpanded by remember { mutableStateOf(false) }
    val roles = listOf("Student", "Faculty", "Admin")

    val roleColor = when {
        currentRole.equals("student", ignoreCase = true) -> Color(0xFF1FA1F4)
        currentRole.equals("faculty", ignoreCase = true) -> Color(0xFF4CAF50)
        currentRole.equals("admin", ignoreCase = true) -> Color(0xFFF44336)
        else -> Color.Gray
    }

    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(s.dp(12))).background(Color(0xFF1E1E1E)).padding(s.dp(14)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(s.dp(44)).clip(CircleShape).background(roleColor.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Icon(imageVector = Icons.Outlined.Person, contentDescription = null, tint = roleColor, modifier = Modifier.size(s.dp(24)))
        }
        Spacer(modifier = Modifier.width(s.dp(12)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildString {
                    val first = user.first ?: ""; val last = user.last ?: ""
                    if (first.isNotBlank() || last.isNotBlank()) append("$first $last".trim())
                    else append(user.username ?: "Unknown")
                },
                color = Color.White, fontSize = s.sp(14), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(text = user.email ?: "No email", color = Color.Gray, fontSize = s.sp(11), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (user.username != null) Text(text = "@${user.username}", color = Color.Gray.copy(alpha = 0.7f), fontSize = s.sp(10))
        }
        Spacer(modifier = Modifier.width(s.dp(8)))
        ExposedDropdownMenuBox(expanded = dropdownExpanded, onExpandedChange = { dropdownExpanded = it }) {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(s.dp(10))).background(if (showSuccess) Color(0xFF4CAF50) else roleColor.copy(alpha = 0.15f))
                    .clickable { dropdownExpanded = true }.menuAnchor().padding(horizontal = s.dp(10), vertical = s.dp(6))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showSuccess) "Updated!" else currentRole.lowercase().replaceFirstChar { it.uppercase() },
                        color = if (showSuccess) Color.White else roleColor, fontSize = s.sp(11), fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(s.dp(4)))
                    Icon(imageVector = Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = if (showSuccess) Color.White else roleColor, modifier = Modifier.size(s.dp(16)))
                }
            }
            ExposedDropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }, containerColor = Color(0xFF2A2A2A)) {
                roles.forEach { roleName ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = roleName,
                                color = when (roleName) {
                                    "Student" -> Color(0xFF1FA1F4); "Faculty" -> Color(0xFF4CAF50); "Admin" -> Color(0xFFF44336); else -> Color.White
                                },
                                fontSize = s.sp(13), fontWeight = if (currentRole.equals(roleName, ignoreCase = true)) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = { onRoleChange(roleName); dropdownExpanded = false }
                    )
                }
            }
        }
    }
}