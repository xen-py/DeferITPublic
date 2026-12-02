package com.gforce.deferit.objects

import kotlinx.serialization.Serializable

/**
 * Data model for locally persisted user accounts.
 *
 * This class is used to store account credentials in SharedPreferences, enabling
 * the "Account Switching" feature. It is marked as [Serializable] for easy
 * conversion to and from JSON.
 *
 * @property username The user's unique username.
 * @property email The user's primary email address.
 * @property role The role assigned to the user (e.g., "Student", "Faculty", "Admin").
 * @property password The user's password (stored locally for session re-authentication).
 */
@Serializable
data class SavedAccount(
    val username: String = "",
    val email: String = "",
    val role: String = "Student",
    val password: String = ""
)
