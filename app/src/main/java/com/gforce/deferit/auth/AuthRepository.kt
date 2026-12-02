package com.gforce.deferit.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.actionCodeSettings
import kotlinx.coroutines.tasks.await

/**
 * Repository class that handles Firebase Authentication operations.
 *
 * This class provides a clean API for the rest of the application to perform
 * authentication-related tasks such as login, registration, email verification,
 * and session management.
 */
class AuthRepository {

    // Initialize Firebase Authentication
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    /**
     * Authenticates a user with email and password.
     * @param email User's email address.
     * @param password User's password.
     * @return The authenticated [FirebaseUser] or null if sign-in failed.
     */
    suspend fun login(email: String, password: String): FirebaseUser? {
        val task = auth.signInWithEmailAndPassword(email, password).await()
        return task.user
    }

    /**
     * Creates a new user account with email and password.
     * @param email User's email address.
     * @param password User's chosen password.
     * @return The newly created [FirebaseUser] or null if registration failed.
     */
    suspend fun register(email: String, password: String): FirebaseUser? {
        val task = auth.createUserWithEmailAndPassword(email, password).await()
        return task.user
    }

    /** Configuration settings for email actions (verification, sign-in links). */
    val actionCodeSettings = actionCodeSettings {
        // URL you want to redirect back to. The domain (www.example.com) for this
        // URL must be whitelisted in the Firebase Console.
        url = "https://as395-a7a1a.firebaseapp.com"
        // This must be true
        handleCodeInApp = true
        setAndroidPackageName(
            "com.gforce.deferit",
            true, // installIfNotAvailable
            "1", // minimumVersion
        )
    }

    /**
     * Sends a passwordless sign-in link to the specified email.
     * @param email The target email address.
     */
    suspend fun sendCode(email: String) {
        auth.sendSignInLinkToEmail(email, actionCodeSettings).await()
    }

    /**
     * Checks if a given link is a sign-in with email link.
     * @param emailLink The link to verify.
     * @return `true` if it's a valid sign-in link.
     */
    fun isSignInWithEmailLink(emailLink: String): Boolean {
        return auth.isSignInWithEmailLink(emailLink)
    }

    /**
     * Completes the sign-in process using an email link.
     * @param email The user's email.
     * @param emailLink The sign-in link received via email.
     * @return The authenticated [FirebaseUser].
     */
    suspend fun signInWithEmailLink(email: String, emailLink: String): FirebaseUser? {
        val task = auth.signInWithEmailLink(email, emailLink).await()
        return task.user
    }

    /**
     * Sends a verification email to the currently logged-in user.
     */
    suspend fun sendVerificationEmail() {
        auth.currentUser?.sendEmailVerification(actionCodeSettings)?.await()
    }

    /**
     * Reloads the current user's profile to fetch the latest state (e.g., email verification status).
     */
    suspend fun reloadUser() {
        auth.currentUser?.reload()?.await()
    }

    /**
     * @return `true` if the current user's email has been verified.
     */
    fun isEmailVerified(): Boolean {
        return auth.currentUser?.isEmailVerified ?: false
    }

    /** Logs the current user out of Firebase. */
    fun logout() {
        auth.signOut()
    }

    /** @return The currently authenticated [FirebaseUser], or null if signed out. */
    fun getCurrentUser(): FirebaseUser? {
        return auth.currentUser
    }

    /**
     * Registers a listener to observe changes in the user's authentication state.
     * @param onUserChanged Callback invoked whenever the auth state changes.
     * @return The created [FirebaseAuth.AuthStateListener].
     */
    fun observeAuthState(onUserChanged: (FirebaseUser?) -> Unit): FirebaseAuth.AuthStateListener {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            onUserChanged(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        return listener
    }


    /**
     * Removes a previously registered auth state listener.
     * @param listener The listener to remove.
     */
    fun removeAuthStateListener(listener: FirebaseAuth.AuthStateListener) {
        auth.removeAuthStateListener(listener)
    }
}
