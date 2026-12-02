package com.gforce.deferit.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gforce.deferit.auth.AuthRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.functions.functions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import androidx.core.content.edit
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.UserID
import com.google.firebase.database.database

/**
 * ViewModel responsible for managing authentication state and user session logic.
 *
 * This ViewModel handles user login, registration, password reset, and role-based
 * navigation. It interacts with [AuthRepository] for Firebase Auth operations
 * and uses [Database] for user role synchronization.
 *
 * @param application The application context.
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository: AuthRepository = AuthRepository()
    private val sharedPreferences = application.getSharedPreferences("LoginPrefs", Context.MODE_PRIVATE)

    private val _user = MutableStateFlow(authRepository.getCurrentUser())
    /** The currently authenticated [FirebaseUser], or null if signed out. */
    val user: StateFlow<FirebaseUser?> = _user

    private val _loading = MutableStateFlow(false)
    /** Indicates if an authentication operation is currently in progress. */
    val loading: StateFlow<Boolean> = _loading

    private val _authenticated = MutableStateFlow(authRepository.getCurrentUser() != null)
    /** Boolean flow indicating if a user is currently logged in. */
    val authenticated: StateFlow<Boolean> = _authenticated

    private val _error = MutableStateFlow<String?>(null)
    /** Flow containing error messages from failed authentication attempts. */
    val error: StateFlow<String?> = _error

    private val _emailSent = MutableStateFlow(false)
    /** Indicates if a verification or password reset email has been successfully sent. */
    val emailSent: StateFlow<Boolean> = _emailSent

    private val _isSending = MutableStateFlow(false)
    /** Indicates if an email (verification/reset) is currently being sent. */
    val isSending: StateFlow<Boolean> = _isSending

    private val _role = MutableStateFlow<String?>(null)
    /** The role of the currently logged-in user (e.g., "admin", "faculty", "student"). */
    val role: StateFlow<String?> = _role

    private val _navigationTarget = MutableStateFlow<String?>(null)
    /** Flow used to trigger navigation to specific screens based on auth events. */
    val navigationTarget: StateFlow<String?> = _navigationTarget

    private var authStateListener: FirebaseAuth.AuthStateListener =
        authRepository.observeAuthState { user ->
            _user.value = user
            _authenticated.value = user != null
            if (user == null) {
                _role.value = null
            }
        }

    override fun onCleared() {
        super.onCleared()
        authRepository.removeAuthStateListener(authStateListener)
    }

    /** Resets the [navigationTarget] to null after a navigation event has been processed. */
    fun clearNavigationTarget() {
        _navigationTarget.value = null
    }

    /**
     * Checks if a valid user session exists on app startup.
     *
     * If a user is found and "Remember Me" was enabled, it initiates role-based login handling.
     * Otherwise, it logs the user out and redirects to the login screen.
     */
    fun checkUserSession() {
        val currentUser = authRepository.getCurrentUser()
        val persistentLogin = sharedPreferences.getBoolean("persistent_login", false)

        if (currentUser != null) {
            if (persistentLogin) {
                viewModelScope.launch {
                    handleSuccessfulLogin(currentUser)
                }
            } else {
                // User chose not to be remembered, so sign them out on restart
                logout()
            }
        } else {
            _navigationTarget.value = "login"
        }
    }

    /**
     * Internal handler to determine navigation destination based on user role.
     *
     * Role lookup order:
     * 1. Firebase Custom Claims (ID Token)
     * 2. Firebase Cloud Functions (`getUserRole`)
     * 3. Firebase Realtime Database (`/users` node)
     *
     * @param user The [FirebaseUser] who just logged in.
     */
    private suspend fun handleSuccessfulLogin(user: FirebaseUser) {
        try {
            _loading.value = true
            _error.value = null
            
            // Force refresh token to get latest custom claims
            val tokenResult = user.getIdToken(true).await()
            var userRole = tokenResult.claims["role"] as? String

            Log.d("AuthViewModel", "User role from claims: $userRole")

            // Fallback: If role is not in claims, try to fetch it via Cloud Function
            if (userRole.isNullOrEmpty()) {
                try {
                    val data = hashMapOf("email" to user.email)
                    val functions = Firebase.functions("us-central1")
                    val result = functions.getHttpsCallable("getUserRole").call(data).await()
                    userRole = (result.data as? Map<*, *>)?.get("role") as? String
                    Log.d("AuthViewModel", "User role from function: $userRole")
                } catch (e: Exception) {
                    Log.e("AuthViewModel", "Error fetching role via functions", e)
                }
            }

            _role.value = userRole

            // Fallback 2: If still no role, look it up from the Realtime Database
            if (userRole.isNullOrEmpty()) {
                try {
                    val snapshot = Firebase.database.reference.child("users")
                        .orderByChild("uuid").equalTo(user.uid)
                        .get().await()
                    for (child in snapshot.children) {
                        val dbRole = child.child("role").getValue(String::class.java)
                        if (!dbRole.isNullOrEmpty()) {
                            userRole = dbRole
                            Log.d("AuthViewModel", "User role from database: $userRole")
                            break
                        }
                    }
                } catch (e: Exception) {
                    Log.e("AuthViewModel", "Error fetching role from database", e)
                }
            }

            val destination = when (userRole?.lowercase()) {
                "admin" -> "admin_home"
                "faculty" -> "faculty_home"
                "student", "students" -> "home"
                "proctor" -> "home"
                else -> "home"
            }

            Log.d("AuthViewModel", "Determined destination: $destination for role: $userRole")
            _navigationTarget.value = destination
            
        } catch (e: Exception) {
            Log.e("AuthViewModel", "Error in handleSuccessfulLogin", e)
            _navigationTarget.value = "home"
        } finally {
            _loading.value = false
        }
    }

    /**
     * Authenticates a user using email and password.
     *
     * @param email The user's email address.
     * @param password The user's password.
     * @param rememberMe If true, the session will be persisted across app restarts.
     */
    fun login(email: String, password: String, rememberMe: Boolean = false) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                // Save persistent login preference
                sharedPreferences.edit { putBoolean("persistent_login", rememberMe)}

                val user = authRepository.login(email, password)
                if (user != null) {
                    _user.value = user
                    _authenticated.value = true
                    handleSuccessfulLogin(user)
                    
                    if (rememberMe) {
                        Log.d("AuthViewModel", "Remember Me enabled for $email")
                    }
                } else {
                    _error.value = "Login failed: User is null"
                }
            } catch (e: Exception) {
                Log.e("AuthViewModel", "Login exception", e)
                _error.value = when (e) {
                    is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException -> "Invalid email or password"
                    is com.google.firebase.auth.FirebaseAuthInvalidUserException -> "User not found"
                    else -> e.localizedMessage ?: "An unexpected error occurred"
                }
            } finally {
                _loading.value = false
            }
        }
    }

    /**
     * Registers a new user account.
     *
     * Automatically links the new Firebase UID to the existing user record in the Realtime Database
     * and sends a verification email.
     *
     * @param email User's email.
     * @param password User's password.
     * @param onResult Callback invoked with the new [FirebaseUser] or null if failed.
     */
    fun register(email: String, password: String, onResult: (FirebaseUser?) -> Unit) {
        viewModelScope.launch {
            _loading.value = true
            try {
                val newUser = authRepository.register(email, password)
                if (newUser != null) {
                    _user.value = newUser
                    _authenticated.value = true
                    val username = sharedPreferences.getString("remembered_username", null)
                    if (username != null) {
                        Database.updateUserSimple(UserID.getUserId(username), 6, newUser.uid)
                    }
                    sendVerificationEmail()
                }
                onResult(newUser)
            } catch (e: Exception) {
                _error.value = e.message ?: "Registration failed"
                onResult(null)
            } finally {
                _loading.value = false
            }
        }
    }

    /** Sends a verification email to the currently logged-in user's address. */
    fun sendVerificationEmail() {
        viewModelScope.launch {
            _isSending.value = true
            try {
                authRepository.sendVerificationEmail()
                _emailSent.value = true
            } catch (e: Exception) {
                _error.value = "Failed to send verification email."
                _emailSent.value = false
            } finally {
                _isSending.value = false
            }
        }
    }

    /**
     * Reloads the Firebase user and checks if their email has been verified.
     * @param onVerified Callback invoked only if verification is successful.
     */
    fun checkEmailVerification(onVerified: () -> Unit) {
        viewModelScope.launch {
            _loading.value = true
            try {
                authRepository.reloadUser()
                if (authRepository.isEmailVerified()) {
                    onVerified()
                } else {
                    _error.value = "Email not verified."
                }
            } catch (e: Exception) {
                _error.value = "Failed to reload user."
            } finally {
                _loading.value = false
            }
        }
    }

    /**
     * Sends a passwordless sign-in link or verification code to the provided email.
     * @param email The target email address.
     */
    fun sendSignInLink(email: String) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                authRepository.sendCode(email)
            } catch (e: Exception) {
                _error.value = "Failed to send sign-in link."
            } finally {
                _loading.value = false
            }
        }
    }

    /**
     * Handles authentication via a Deep Link (Email Link Authentication).
     * @param intentData The raw URI data from the incoming intent.
     */
    fun signInWithEmailLink(intentData: String?) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            if (intentData != null && authRepository.isSignInWithEmailLink(intentData)) {
                try {
                    val userInfoFile = File(getApplication<Application>().cacheDir, "UserInFo")
                    if (userInfoFile.exists()) {
                        val content = userInfoFile.readText()
                        val parts = content.split(",")
                        if (parts.size >= 3) {
                            val email = parts[2]
                            val user = authRepository.signInWithEmailLink(email, intentData)
                            if (user != null) {
                                _user.value = user
                                _authenticated.value = true
                                handleSuccessfulLogin(user)
                            }
                        } else {
                            _error.value = "Invalid user info file."
                        }
                    } else {
                        _error.value = "User info file not found."
                    }
                } catch (e: Exception) {
                    _error.value = e.message ?: "An error occurred"
                }
            } else {
                _error.value = "Not a sign-in link."
            }
            _loading.value = false
        }
    }

    /**
     * Invokes a Firebase Cloud Function to retrieve the role assigned to an email.
     * @param email The email to query.
     * @param onResult Callback returning (Role, ErrorMessage).
     */
    fun getUserRole(email: String, onResult: (String?, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val data = hashMapOf("email" to email)
                val functions = Firebase.functions("us-central1")
                val result = functions.getHttpsCallable("getUserRole").call(data).await()
                val roleResult = (result.data as? Map<*, *>)?.get("role") as? String
                onResult(roleResult, null)
            } catch (e: Exception) {
                onResult(null, e.message)
            }
        }
    }

    /**
     * Invokes a Firebase Cloud Function to set or update a user's role.
     * @param email The user's email.
     * @param role The new role to assign.
     * @param onResult Callback returning (SuccessMessage, ErrorMessage).
     */
    fun setUserRole(email: String, role: String, onResult: (String?, String?) -> Unit) {
        viewModelScope.launch {
            try {
                // Force refresh token to ensure the server sees the latest claims
                FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await()

                val data = hashMapOf("email" to email, "role" to role)
                val functions = Firebase.functions("us-central1")
                val result = functions.getHttpsCallable("setUserRole").call(data).await()
                val message = (result.data as? Map<*, *>)?.get("message") as? String
                onResult(message, null)
            } catch (e: Exception) {
                onResult(null, e.message)
            }
        }
    }

    /**
     * Signs out the current user, clears persistence preferences, and redirects to Login.
     */
    fun logout() {
        authRepository.logout()
        sharedPreferences.edit { putBoolean("persistent_login", false) }
        _user.value = null
        _authenticated.value = false
        _role.value = null
        _navigationTarget.value = "login"
    }
}
