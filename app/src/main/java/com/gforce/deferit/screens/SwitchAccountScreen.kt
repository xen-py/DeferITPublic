package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.objects.SavedAccount
import com.gforce.deferit.viewmodel.SignUpInViewModel
import com.gforce.deferit.viewmodel.UserUiState
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import com.google.firebase.functions.functions

/**
 * Screen allowing users to switch between different accounts saved on the current device.
 * 
 * This screen displays a list of accounts that have been previously logged into on this device.
 * It fetches real-time role information from Firebase (via Custom Claims and Database) to 
 * ensure the correct permissions are reflected before a user switches.
 * 
 * Features:
 * - Real-time role resolution for each saved account.
 * - Loading indicators while accounts or roles are being fetched.
 * - Option to add a new account by navigating back to the sign-in flow.
 * - Integration with [SignUpInViewModel] to perform the actual sign-in switch.
 * 
 * @param vm The [SignUpInViewModel] managing account data and sign-in state.
 * @param onAccountSwitched Callback triggered when an account is successfully swapped.
 * @param onAddAccount Callback to navigate to the sign-in screen for a new account.
 * @param onBack Callback to return to the previous screen.
 */
@Composable
fun SwitchAccountScreen(
    modifier: Modifier = Modifier,
    vm: SignUpInViewModel,
    onAccountSwitched: (String, String) -> Unit = { _, _ -> },
    onAddAccount: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    val firebaseAccounts by vm.savedAccounts.collectAsState()
    val uiState by vm.uiState.collectAsState()
    val currentEmail by vm.email.collectAsState()

    // Track loading state for role resolution
    var rolesLoading by remember { mutableStateOf(true) }
    var resolvedRoles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    // Filter accounts to only those present on this local device
    val deviceAccounts = remember(firebaseAccounts) {
        val deviceEmails = vm.getSavedAccounts().map { it.email }.toSet()
        firebaseAccounts.filter { deviceEmails.contains(it.email) }
    }

    val accountEmailKey = remember(deviceAccounts) {
        deviceAccounts.joinToString(",") { it.email }
    }

    // Resolve roles for each account via Database and Cloud Functions
    LaunchedEffect(accountEmailKey) {
        if (deviceAccounts.isEmpty()) {
            rolesLoading = false
            return@LaunchedEffect
        }

        rolesLoading = true
        val roles = mutableMapOf<String, String>()

        Firebase.database.reference.child("users")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (child in snapshot.children) {
                        val email = child.child("email").getValue(String::class.java) ?: ""
                        val dbRole = child.child("role").getValue(String::class.java)
                        if (email.isNotEmpty() && dbRole != null) {
                            roles[email] = dbRole.replaceFirstChar { it.uppercase() }
                        }
                    }

                    val accountsToCheck = deviceAccounts.filter { it.email.isNotEmpty() }
                    if (accountsToCheck.isEmpty()) {
                        resolvedRoles = roles.toMap()
                        rolesLoading = false
                        return
                    }

                    val functions = Firebase.functions("us-central1")
                    var checkedCount = 0

                    accountsToCheck.forEach { account ->
                        functions.getHttpsCallable("getUserRole")
                            .call(hashMapOf("email" to account.email))
                            .addOnSuccessListener { result ->
                                val role = (result.data as? Map<*, *>)?.get("role") as? String
                                if (role != null) {
                                    roles[account.email] = role.replaceFirstChar { it.uppercase() }
                                }
                                checkedCount++
                                if (checkedCount == accountsToCheck.size) {
                                    resolvedRoles = roles.toMap()
                                    rolesLoading = false
                                }
                            }
                            .addOnFailureListener {
                                checkedCount++
                                if (checkedCount == accountsToCheck.size) {
                                    resolvedRoles = roles.toMap()
                                    rolesLoading = false
                                }
                            }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    rolesLoading = false
                }
            })
    }

    // Merge identity data with resolved roles
    val localAccounts = remember(deviceAccounts, resolvedRoles) {
        deviceAccounts.map { account ->
            val role = resolvedRoles[account.email] ?: account.role
            account.copy(role = role)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(containerColor = Color(0xFF121212)) { innerPadding ->
            Column(
                modifier = modifier.fillMaxSize().padding(innerPadding)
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
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(s.dp(4)))
                    Column {
                        Text(text = "Switch Account", color = Color.White, fontSize = s.sp(22), fontWeight = FontWeight.Bold)
                        Text(
                            text = "${localAccounts.size} account(s) on this device",
                            color = Color.Gray,
                            fontSize = s.sp(12)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(16)))

                Text(
                    text = "Select an account to switch to",
                    color = Color.Gray,
                    fontSize = s.sp(13),
                    modifier = Modifier.padding(horizontal = s.dp(20))
                )

                Spacer(modifier = Modifier.height(s.dp(16)))

                if (rolesLoading) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF1FA1F4))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = s.dp(16))
                    ) {
                        if (localAccounts.isEmpty()) {
                            item {
                                Text(
                                    text = "No other accounts saved on this device.",
                                    color = Color.Gray,
                                    fontSize = s.sp(14),
                                    modifier = Modifier.padding(vertical = s.dp(20), horizontal = s.dp(4))
                                )
                            }
                        } else {
                            items(localAccounts) { account ->
                                val isCurrent = account.email == currentEmail
                                SavedAccountCard(
                                    account = account,
                                    isCurrent = isCurrent,
                                    onClick = {
                                        if (!isCurrent) {
                                            vm.signIn(
                                                user = account.username,
                                                pass = account.password,
                                                onResult = { success ->
                                                    if (success) onAccountSwitched(account.email, account.password)
                                                }
                                            )
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(s.dp(10)))
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(s.dp(8)))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(s.dp(12)))
                                    .background(Color(0xFF1E1E1E))
                                    .clickable { onAddAccount() }
                                    .padding(s.dp(16)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(s.dp(48))
                                        .clip(CircleShape)
                                        .background(Color(0xFF1FA1F4).copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add account",
                                        tint = Color(0xFF1FA1F4),
                                        modifier = Modifier.size(s.dp(24))
                                    )
                                }
                                Spacer(modifier = Modifier.width(s.dp(12)))
                                Text(
                                    text = "Sign in with another account",
                                    color = Color(0xFF1FA1F4),
                                    fontSize = s.sp(14),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Loading overlay for sign-in processing
        if (uiState is UserUiState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF1FA1F4))
            }
        }
    }
}

/**
 * Card displaying information for a saved account.
 * 
 * @param account The [SavedAccount] data.
 * @param isCurrent Boolean indicating if this is the currently active account.
 * @param onClick Triggered when the card is tapped.
 */
@Composable
fun SavedAccountCard(
    account: SavedAccount,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val s = rememberScale()
    val roleColor = when (account.role.lowercase()) {
        "student" -> Color(0xFF1FA1F4)
        "faculty" -> Color(0xFF4CAF50)
        "proctor" -> Color(0xFFFFC107)
        "admin" -> Color(0xFFF44336)
        else -> Color.Gray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(s.dp(12)))
            .background(if (isCurrent) roleColor.copy(alpha = 0.1f) else Color(0xFF1E1E1E))
            .clickable { onClick() }
            .padding(s.dp(16)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(s.dp(48))
                .clip(CircleShape)
                .background(roleColor.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Outlined.Person, contentDescription = null, tint = roleColor, modifier = Modifier.size(s.dp(28)))
        }

        Spacer(modifier = Modifier.width(s.dp(12)))

        Column(modifier = Modifier.weight(1f)) {
            Text(text = account.username, color = Color.White, fontSize = s.sp(15), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = account.email, color = Color.Gray, fontSize = s.sp(12), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Spacer(modifier = Modifier.width(s.dp(8)))

        Column(horizontalAlignment = Alignment.End) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(s.dp(8)))
                    .background(roleColor.copy(alpha = 0.15f))
                    .padding(horizontal = s.dp(10), vertical = s.dp(4))
            ) {
                Text(
                    text = account.role.replaceFirstChar { it.uppercase() },
                    color = roleColor,
                    fontSize = s.sp(11),
                    fontWeight = FontWeight.Bold
                )
            }
            if (isCurrent) {
                Spacer(modifier = Modifier.height(s.dp(4)))
                Text(text = "Current", color = roleColor, fontSize = s.sp(9), fontWeight = FontWeight.Bold)
            }
        }
    }
}