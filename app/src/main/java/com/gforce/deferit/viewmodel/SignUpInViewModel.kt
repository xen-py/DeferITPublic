package com.gforce.deferit.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gforce.deferit.database.Database
import com.gforce.deferit.database.User
import com.gforce.deferit.database.UserID
import com.gforce.deferit.objects.SavedAccount
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import androidx.core.content.edit
import com.gforce.deferit.objects.Exam
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * ViewModel responsible for managing user registration, sign-in logic, and local account persistence.
 *
 * This ViewModel handles:
 * - Creating new user records in the database.
 * - Authenticating users against Firebase and the local user mapping.
 * - Managing "Saved Accounts" for quick switching on the same device.
 * - Calculating and storing alarm timestamps for upcoming exams.
 *
 * @param application The application context.
 */
class SignUpInViewModel(application: Application): AndroidViewModel(application) {
    private val sharedPreferences = application.getSharedPreferences("LoginPrefs", Context.MODE_PRIVATE)
    private val examPreferences = application.getSharedPreferences("ExamPrefs", Context.MODE_PRIVATE)

    /** Internal database ID for the user (hashed username), distinct from Firebase UID. */
    val uid = MutableStateFlow("")
    /** Firebase Authentication UID. */
    val uuid = MutableStateFlow("")
    /** The username currently entered in the form, or the last remembered username. */
    val username = MutableStateFlow(sharedPreferences.getString("remembered_username", "") ?: "")
    /** The password currently entered in the form. */
    val password = MutableStateFlow("")
    /** User's email address. */
    var email = MutableStateFlow("")
    /** User's first name. */
    var firstName = MutableStateFlow("")
    /** User's last name. */
    var lastName = MutableStateFlow("")
    /** Indicates if a verification email has been sent during the current flow. */
    var emailSent = MutableStateFlow(false)
    /** Indicates if the user has pressed the "Send" button (for 2FA or reset). */
    var sendPressed = MutableStateFlow(false)

    private val _uiState = MutableStateFlow<UserUiState>(UserUiState.Idle)
    /** The current state of the UI (Idle, Loading, Success, or Error). */
    val uiState: StateFlow<UserUiState> = _uiState

    // New StateFlow for real-time Firebase accounts
    private val _savedAccounts = MutableStateFlow<List<SavedAccount>>(emptyList())
    /** List of accounts saved on this device, synced with Firebase for persistence. */
    val savedAccounts: StateFlow<List<SavedAccount>> = _savedAccounts

    init {
        viewModelScope.launch {
            fetchSavedAccounts()
        }
    }

    // --- FIREBASE LOGIC ---

    /**
     * Backs up a user's account details to the "saved_accounts" node in Firebase.
     * This allows account switching to be more robust.
     *
     * @param user The [User] object to back up.
     */
    fun saveAccountToFirebase(user: User) {
        viewModelScope.launch {
            try {
                val database = FirebaseDatabase.getInstance().getReference("saved_accounts")
                val userId = UserID.getUserId(user.username ?: "")

                val accountToSave = SavedAccount(
                    username = user.username ?: "",
                    email = user.email ?: "",
                    password = user.password ?: ""
                )

                database.child(userId).setValue(accountToSave)
                    .addOnSuccessListener {
                        Log.d("Firebase", "Account successfully saved to cloud!")
                    }
            } catch (e: Exception) {
                Log.e("Firebase", "Error saving account: ${e.message}")
            }
        }
    }

    /**
     * Fetches saved accounts from Firebase that match the emails stored locally on this device.
     */
    fun fetchSavedAccounts() {
        // Only show accounts that have been explicitly logged into on THIS device.
        // We cross-reference Firebase (source of truth for account data like role/username)
        // against local SharedPreferences (source of truth for which accounts this device knows about).
        val database = FirebaseDatabase.getInstance().getReference("saved_accounts")

        database.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Local emails = accounts the user has actually logged into on this device
                val localEmails = getSavedAccounts().map { it.email }.toSet()

                val filteredList = mutableListOf<SavedAccount>()
                for (child in snapshot.children) {
                    val account = child.getValue(SavedAccount::class.java)
                    // Only include if this device has seen this account before
                    if (account != null && localEmails.contains(account.email)) {
                        filteredList.add(account)
                    }
                }
                _savedAccounts.value = filteredList
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("Firebase", "Failed to fetch accounts: ${error.message}")
                _savedAccounts.value = getSavedAccounts()
            }
        })
    }

    /**
     * Call this after saveAccount() to force _savedAccounts to refresh immediately
     * from local storage without waiting for the Firebase listener to re-fire.
     * The Firebase listener only fires when Firebase data changes — it won't
     * re-fire just because local SharedPreferences changed.
     */
    fun refreshLocalAccounts() {
        val database = FirebaseDatabase.getInstance().getReference("saved_accounts")
        database.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val localEmails = getSavedAccounts().map { it.email }.toSet()
                val filteredList = mutableListOf<SavedAccount>()
                for (child in snapshot.children) {
                    val account = child.getValue(SavedAccount::class.java)
                    if (account != null && localEmails.contains(account.email)) {
                        filteredList.add(account)
                    }
                }
                _savedAccounts.value = filteredList
            }
            override fun onCancelled(error: DatabaseError) {
                _savedAccounts.value = getSavedAccounts()
            }
        })
    }

    /** Saves the username to SharedPreferences for "Remember Me" functionality. */
    fun saveRememberedUsername(username: String) {
        sharedPreferences.edit { putString("remembered_username", username) }

    }

    /** Clears the remembered username from SharedPreferences. */
    fun clearRememberedUsername() {
        sharedPreferences.edit { remove("remembered_username") }
    }

    /**
     * Calculates and saves alarm timestamps for a list of exams.
     *
     * Alarms are set for:
     * 1. The exact start time of the exam.
     * 2. 24, 48, and 72 hours before the exam.
     *
     * @param exams The list of [Exam]s to schedule alarms for.
     */
    fun saveExamAlarms(exams: ArrayList<Exam>) {
        for (exam in exams) {
            val precise = convertExamDateToMillis(exam)
            //saves hour and minute of start time
            if (precise > System.currentTimeMillis()) {
                examPreferences.edit { putLong(exam.name, precise) }
                for (interval in 0..2) {
                    val timesBefore = arrayOf(24, 48, 72)
                    val time = convertExamDateToMillis(exam, timesBefore[interval])
                    if (time > System.currentTimeMillis())
                        examPreferences.edit { putLong(exam.name + timesBefore[interval], time) }
                    else
                        examPreferences.edit { remove(exam.name + timesBefore[interval]) }
                }
            }else{
                examPreferences.edit { remove(exam.name) }
            }

        }

    }

    /**
     * Converts an [Exam]'s date and time slot into a millisecond timestamp.
     * @param exam The exam to convert.
     * @return The timestamp in milliseconds, or 0 if conversion fails.
     */
    fun convertExamDateToMillis(exam: Exam): Long {
        try {
            val dateString = exam.date ?: return 0
            val startTime = exam.getSlot().startTime ?: return 0

            val sdf = SimpleDateFormat("MM/dd/yyyy", Locale.US)
            val examDate = sdf.parse(dateString) ?: return 0

            val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)
            val timeDate = timeFormat.parse(startTime) ?: return 0

            val timeCalendar = Calendar.getInstance().apply { time = timeDate }

            return Calendar.getInstance().apply {
                time = examDate
                set(Calendar.HOUR_OF_DAY, timeCalendar.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, timeCalendar.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } catch (e: Exception) {
            return 0
        }
    }

    /**
     * Converts an [Exam]'s date/time into a millisecond timestamp offset by a number of hours.
     * @param exam The exam to convert.
     * @param minusHours The number of hours to subtract from the start time.
     * @return The offset timestamp in milliseconds.
     */
    fun convertExamDateToMillis(exam: Exam, minusHours: Int): Long {
        try {
            val millis = convertExamDateToMillis(exam)
            if (millis == 0L) return 0

            return Calendar.getInstance().apply {
                timeInMillis = millis
                add(Calendar.HOUR_OF_DAY, -minusHours)
            }.timeInMillis
        } catch (_: Exception) {
            return 0
        }
    }


    /** Retrieves the list of accounts saved locally in SharedPreferences. */
    fun getSavedAccounts(): List<SavedAccount> {
        val jsonString = sharedPreferences.getString("saved_accounts", null) ?: return emptyList()
        return try {
            Json.decodeFromString<List<SavedAccount>>(jsonString)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Adds or updates an account in the local SharedPreferences list. */
    fun saveAccount(account: SavedAccount) {
        val currentAccounts = getSavedAccounts().toMutableList()
        currentAccounts.removeAll { it.email == account.email }
        currentAccounts.add(account)
        val jsonString = Json.encodeToString(currentAccounts)
        sharedPreferences.edit { putString("saved_accounts", jsonString) }
    }

    /**
     * Registers a new user in the Realtime Database and saves the account locally and to Firebase cloud.
     *
     * @param user Username.
     * @param pass Password.
     * @param mail Email address.
     * @param onResult Callback invoked with the success status.
     */
    fun signUp(user: String = this.username.value,
               pass: String = this.password.value,
               mail: String = this.email.value,
               onResult: (Boolean) -> Unit){
        viewModelScope.launch {
            _uiState.value = UserUiState.Loading
            try {
                val userId = UserID.getUserId(user)
                uid.value = userId

                // Create the user object
                val userObj = User(
                    username = user,
                    password = pass,
                    email = mail,
                    first = firstName.value.ifEmpty { null },
                    last = lastName.value.ifEmpty { null },
                    universityId = "Grant MacEwan University",
                    uuid = uuid.value,
                    examList = ArrayList()
                )

                if (Database.addUserSimple(userId, userObj)) {

                    // 1. SAVE LOCALLY: Add to SharedPreferences so it shows on THIS device
                    val account = SavedAccount(
                        username = user,
                        email = mail,
                        role = "Student",
                        password = pass
                    )
                    saveAccount(account)

                    // 2. SAVE TO FIREBASE: Backup to the cloud
                    saveAccountToFirebase(userObj)

                    _uiState.value = UserUiState.Success(userObj)
                    onResult(true)
                } else {
                    _uiState.value = UserUiState.Error("Could not add user to database.")
                    onResult(false)
                }
            } catch (e: Exception){
                _uiState.value = UserUiState.Error(e.message ?: "Error signing up")
                onResult(false)
            }
        }
    }

    /**
     * Authenticates a user against the Realtime Database and Firebase Auth.
     *
     * If successful, it updates the local saved accounts and triggers "Remember Me" logic.
     *
     * @param user Username.
     * @param pass Password.
     * @param onResult Callback invoked with the success status.
     */
    fun signIn(user: String = this.username.value,
               pass: String = this.password.value,
               onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.value = UserUiState.Loading
            try {
                val userId = UserID.getUserId(user)
                val existingUser = Database.getUserSimple(userId)

                if (existingUser == null) {
                    _uiState.value = UserUiState.Error("Invalid credentials")
                    onResult(false)
                    return@launch
                }

                val userEmail = existingUser.email ?: ""
                if (userEmail.isEmpty()) {
                    _uiState.value = UserUiState.Error("No email found for this account")
                    onResult(false)
                    return@launch
                }

                email.value = userEmail

                // Authenticate with Firebase Auth using the looked-up email
                com.google.firebase.Firebase.auth.signInWithEmailAndPassword(userEmail, pass)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            viewModelScope.launch {
                                // Save locally to register this device to the account
                                val account = SavedAccount(
                                    username = existingUser.username ?: "",
                                    email = existingUser.email ?: "",
                                    password = pass
                                )
                                saveAccount(account)

                                // Force _savedAccounts to update immediately —
                                // the persistent listener won't re-fire just because
                                // local SharedPreferences changed.
                                refreshLocalAccounts()

                                // Save to Firebase
                                saveAccountToFirebase(existingUser)

                                // Update the password in the database to match the new one
                                Database.updateUserSimple(userId, 2, pass)

                                uid.value = userId
                                _uiState.value = UserUiState.Success(existingUser)
                                saveRememberedUsername(user)
                                onResult(true)
                            }
                        } else {
                            _uiState.value = UserUiState.Error("Invalid password")
                            onResult(false)
                        }
                    }
            } catch (e: Exception) {
                _uiState.value = UserUiState.Error(e.message ?: "Error")
                onResult(false)
            }
        }
    }
}

/**
 * Sealed class representing the current state of a user's sign-up or sign-in process.
 */
sealed class UserUiState {
    /** Initial state. */
    object Idle : UserUiState()
    /** Processing state (e.g., waiting for database/auth response). */
    object Loading : UserUiState()
    /** State after a successful operation, containing the [User] data. */
    data class Success(val user: User) : UserUiState()
    /** State if the operation failed. Includes an error [message]. */
    data class Error(val message: String) : UserUiState()
}