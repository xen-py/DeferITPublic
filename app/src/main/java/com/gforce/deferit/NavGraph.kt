package com.gforce.deferit

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gforce.deferit.database.Database
import com.gforce.deferit.screens.*
import com.gforce.deferit.screens.EmailVerificationScreen
import com.gforce.deferit.screens.FailedLoginScreen
import com.gforce.deferit.screens.ForgotPasswordScreen
import com.gforce.deferit.screens.HomeScreen
import com.gforce.deferit.screens.LoadingScreen
import com.gforce.deferit.screens.LoginScreen
import com.gforce.deferit.screens.PasswordUpdatedScreen
import com.gforce.deferit.screens.ResetPasswordScreen
import com.gforce.deferit.screens.SignInScreen
import com.gforce.deferit.screens.SignUpScreen
import com.gforce.deferit.screens.TwoFactorScreen
import com.gforce.deferit.screens.FacultyHomeScreen
import com.gforce.deferit.screens.DeferralRequestScreen
import com.gforce.deferit.screens.ProctorAvailabilityScreen
import com.gforce.deferit.viewmodel.AuthViewModel
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.viewmodel.SignUpInViewModel
import com.gforce.deferit.viewmodel.UserUiState
import com.gforce.deferit.database.UserID
import com.gforce.deferit.objects.NotifManager
import kotlinx.coroutines.launch
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import java.lang.Thread.sleep

/**
 * Factory method to provide a [SignUpInViewModel] instance.
 * @param application The current application context.
 * @return A new or existing instance of [SignUpInViewModel].
 */
fun getViewModel(application: Application): SignUpInViewModel {
    return SignUpInViewModel(application)
}

/**
 * Factory method to provide an [AuthViewModel] instance.
 * @param application The current application context.
 * @return A new or existing instance of [AuthViewModel].
 */
fun getAuthViewModel(application: Application): AuthViewModel {
    return AuthViewModel(application)
}

/**
 * The central navigation hub for the DeferIT application.
 *
 * This Composable defines the [NavHost] and all its routes, managing the transitions
 * between different screens such as Authentication (Login/SignUp), Student Home,
 * Faculty Home, and Admin Home.
 *
 * It also handles global effects like:
 * - Session checking on app start.
 * - Reactive navigation targets from ViewModels.
 * - Notification display on login.
 * - Fetching the current user's display name from Firebase.
 *
 * @param application The application context for ViewModel initialization.
 * @param showNotification A callback to trigger system notifications.
 */
@Composable
fun AppNavigation(application: Application, showNotification: (String, String) -> Unit) {
    val navController = rememberNavController()
    val vm = remember { getViewModel(application) }
    val authViewModel = remember { getAuthViewModel(application) }

    // Single shared DeferralViewModel — scoped to the nav graph, not individual routes.
    // This prevents re-fetching every time you navigate to exam_search or deferral_request.
    val deferralViewModel: DeferralViewModel = viewModel()

    val db = Database

    val navigationTarget by authViewModel.navigationTarget.collectAsState()
    val user by authViewModel.user.collectAsState()
    var currentUsername by remember { mutableStateOf("") }

    // Listener for the current user's profile data (specifically the username).
    // Cleans up the listener when the UID changes or the app leaves composition.
    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            onDispose {}
            return@DisposableEffect onDispose {}
        }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                for (child in snapshot.children) {
                    val username = child.child("username").getValue(String::class.java) ?: ""
                    if (username.isNotEmpty()) {
                        currentUsername = username
                        return
                    }
                }
                currentUsername = user?.email ?: ""
            }
            override fun onCancelled(error: DatabaseError) {
                currentUsername = user?.email ?: ""
            }
        }

        val ref = Firebase.database.reference.child("users")
            .orderByChild("uuid").equalTo(uid)
        ref.addValueEventListener(listener)

        onDispose {
            ref.removeEventListener(listener)
        }
    }

    // Reactive navigation effect: Navigates whenever the AuthViewModel sets a new target.
    LaunchedEffect(navigationTarget) {
        navigationTarget?.let { target ->
            navController.navigate(target) {
                if (target == "home" || target == "admin_home" || target == "faculty_home" || target == "login") {
                    popUpTo(0) { inclusive = true }
                } else {
                    popUpTo(navController.currentBackStackEntry?.destination?.route ?: "loading") { inclusive = true }
                }
                launchSingleTop = true
            }
            authViewModel.clearNavigationTarget()
        }
    }

    // Effect to display pending notifications on app launch if the user is logged in.
    LaunchedEffect(key1 = true) {
        if (vm.username.value != "") {
            val username = vm.username.value
            val notifs = NotifManager.getNotificationsOfTypeFromDatabase(UserID.getUserId(username), 0)
            if (notifs != null) {
                for (notif in notifs) {
                    NotifManager.showNotification(application, notif)
                    NotifManager.changeNotificationStatus(UserID.getUserId(username), notif, "Read")
                    sleep(1000)
                }
            }
        }
    }

    NavHost(navController = navController, startDestination = "loading") {

        /** Entry point: Checks for an existing login session. */
        composable("loading") {
            LaunchedEffect(Unit) { authViewModel.checkUserSession() }
            LoadingScreen()
        }

        /** Landing screen for unauthenticated users. */
        composable("login") {
            LoginScreen(
                onGetStarted = { navController.navigate("signup") },
                onAlreadyHaveAccount = { navController.navigate("signin") }
            )
        }

        /** Screen for creating a new student/faculty account. */
        composable("signup") {
            SignUpScreen(
                vm = vm,
                onSignUpSuccess = {
                    val email = vm.email.value
                    val password = vm.password.value
                    val username = vm.username.value

                    authViewModel.register(email, password) { firebaseUser ->
                        if (firebaseUser != null) {
                            vm.uuid.value = firebaseUser.uid
                            vm.signUp(username, password, email) { signUpSuccess ->
                                if (signUpSuccess) {
                                    vm.viewModelScope.launch {
                                        try {
                                            val internalUid = vm.uid.value
                                            val uuid = vm.uuid.value
                                            val updateSuccess = db.updateUserSimple(internalUid, 6, uuid)
                                            if (updateSuccess == true) {
                                                navController.navigate("email_verification")
                                            } else {
                                                showNotification("Error", "User saved but Firebase link failed.")
                                            }
                                        } catch (e: Exception) {
                                            showNotification("Error", "Exception linking account: ${e.message}")
                                        }
                                    }
                                } else {
                                    val currentState = vm.uiState.value
                                    val errorMsg = if (currentState is UserUiState.Error) currentState.message
                                    else "Database write failed. Check permissions/connection."
                                    showNotification("Error", errorMsg)
                                }
                            }
                        } else {
                            val error = authViewModel.error.value ?: "Registration failed"
                            showNotification("Error", error)
                        }
                    }
                },
                onNavigateToSignIn = {
                    navController.navigate("signin") { popUpTo("signup") { inclusive = true } }
                }
            )
        }

        /** Post-signup screen requiring the user to verify their email address. */
        composable("email_verification") {
            val emailSent by authViewModel.emailSent.collectAsState()
            val isSending by authViewModel.isSending.collectAsState()
            EmailVerificationScreen(
                emailSent = emailSent,
                isSending = isSending,
                onSendVerificationEmail = { authViewModel.sendVerificationEmail(); true },
                onCheckVerification = { authViewModel.checkEmailVerification { navController.navigate("signin") } }
            )
        }

        /** Optional screen for two-factor authentication (if enabled). */
        composable("two_factor") {
            TwoFactorScreen(
                vm = vm,
                onSend = { authViewModel.sendSignInLink(vm.email.value); vm.sendPressed.value = true },
                onResendEmail = { authViewModel.sendSignInLink(vm.email.value) }
            )
        }

        /** Standard email/password login screen. */
        composable("signin") {
            SignInScreen(
                vm = vm,
                onSignIn = { rememberMe ->
                    vm.signIn(onResult = { success ->
                        if (success) {
                            if (rememberMe) vm.saveRememberedUsername(vm.username.value)
                            else vm.clearRememberedUsername()
                            authViewModel.login(vm.email.value, vm.password.value, rememberMe)
                            val user = (vm.uiState.value as? UserUiState.Success)?.user
                            user?.examList?.let { vm.saveExamAlarms(it) }
                        }
                    })
                },
                onForgotPassword = { navController.navigate("forgot_password") },
                onNavigateToSignUp = { navController.navigate("signup") }
            )
        }

        /** Main dashboard for Students. */
        composable("home") {
            HomeScreen(
                authViewModel = authViewModel,
                deferralViewModel = deferralViewModel,
                onNavigateToDeferralRequest = { deferralViewModel.clearForm(); navController.navigate("exam_search") },
                onNavigateToDeferralStatus = { navController.navigate("student_deferrals") },
                onNavigateToHome = {},
                onSearch = { navController.navigate("exam_search") },
                onNavigateToMessages = { navController.navigate("conversations") },
                onNavigateToProfile = { navController.navigate("student_stats") },
                onSwitchAccount = { navController.navigate("switch_account") }
            )
        }

        /** View history and current status of a student's deferral requests. */
        composable("student_deferrals") {
            val user by authViewModel.user.collectAsState()
            StudentDeferralsStatusScreen(
                studentId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                deferralViewModel = deferralViewModel
            )
        }

        /** Displays student profile and academic statistics. */
        composable("student_stats") {
            val user by authViewModel.user.collectAsState()
            StudentStatsScreen(
                studentId = user?.uid ?: "",
                onBack = { navController.popBackStack() }
            )
        }

        /** View for faculty members to see courses they are currently teaching. */
        composable("faculty_my_courses") {
            val user by authViewModel.user.collectAsState()
            FacultyMyCoursesScreen(
                facultyId = user?.uid ?: "",
                onBack = { navController.popBackStack() }
            )
        }

        /** Search and filter exams to select one for deferral. */
        composable("exam_search") {
            val user by authViewModel.user.collectAsState()
            ExamSearchScreen(
                vm = deferralViewModel,
                studentId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                onFinish = {
                    navController.navigate("submission_success") {
                        popUpTo("home") { inclusive = false }
                    }
                },
                onNavigateToHome = { navController.popBackStack("home", inclusive = false) },
                onNavigateToMessages = { navController.navigate("conversations") }
            )
        }

        /** Form to provide reasons and documents for a deferral request. */
        composable("deferral_request") {
            val user by authViewModel.user.collectAsState()
            DeferralRequestScreen(
                studentId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                onSubmitSuccess = { navController.navigate("submission_success") },
                deferralViewModel = deferralViewModel
            )
        }

        /** Confirmation screen shown after successful request submission. */
        composable("submission_success") {
            SubmissionSuccessScreen(
                onReturnHome = {
                    deferralViewModel.resetStatus()
                    navController.navigate("home") { popUpTo("home") { inclusive = true } }
                }
            )
        }

        /** Main dashboard for Administrators. */
        composable("admin_home") {
            AdminHomeScreen(
                authViewModel = authViewModel,
                onNavigateToSchedule = { navController.navigate("admin_assignment") },
                onNavigateToMessages = { navController.navigate("conversations") },
                onNavigateToRoles = { navController.navigate("admin_roles") },
                onSwitchAccount = { navController.navigate("switch_account") },
                onNavigateToAiAnalytics = { navController.navigate("ai_analytics") }
            )
        }

        /** Main dashboard for Faculty members. */
        composable("faculty_home") {
            FacultyHomeScreen(
                authViewModel = authViewModel,
                onNavigateToProctoring = { navController.navigate("faculty_proctoring") },
                onNavigateToMessages = { navController.navigate("conversations") },
                onNavigateToExams = { navController.navigate("faculty_my_courses") },
                onNavigateToDeferrals = { navController.navigate("deferrals") },
                onNavigateToUploadExam = { navController.navigate("upload_exam") },
                onSwitchAccount = { navController.navigate("switch_account") }
            )
        }

        /** Review screen for faculty to approve or deny pending student deferrals. */
        composable("deferrals") {
            val user by authViewModel.user.collectAsState()
            FacultyDeferralsReviewScreen(
                facultyId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                deferralViewModel = deferralViewModel
            )
        }

        /** Screen to initiate password recovery via email. */
        composable("forgot_password") {
            ForgotPasswordScreen(onBackToLogin = { navController.navigate("signin") })
        }

        /** Screen to enter a new password after recovery. */
        composable("reset_password") {
            ResetPasswordScreen(
                onContinue = { navController.navigate("password_updated") },
                onCancel = { navController.navigate("signin") }
            )
        }

        /** Success screen after a successful password reset. */
        composable("password_updated") {
            PasswordUpdatedScreen(
                onLogin = { navController.navigate("signin") { popUpTo("login") { inclusive = false } } }
            )
        }

        /** Feedback screen for unsuccessful login attempts. */
        composable("FailedLogin") { FailedLoginScreen() }

        /** Screen for faculty to upload digital exam copies for deferral sessions. */
        composable("upload_exam") {
            val user by authViewModel.user.collectAsState()
            UploadExamScreen(
                facultyId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                onSubmit = { navController.popBackStack() }
            )
        }

        /** Screen for proctors to set their weekly availability. */
        composable("ProctorAvailabilty") {
            ProctorAvailabilityScreen(
                userId = vm.uid.collectAsState().value,
                onSave = { navController.popBackStack() }
            )
        }

        // =====================
        // ADMIN SCREENS
        // =====================

        /** Admin tool to assign proctors to specific deferral slots. */
        composable("admin_assignment") {
            AdminProctorAssignmentScreen(
                onNavigateToHome = {
                    navController.navigate("admin_home") {
                        popUpTo("admin_home") { inclusive = true }
                    }
                },
                onNavigateToSettings = {},
                onNavigateToMessages = { navController.navigate("conversations") }
            )
        }

        /** Admin tool for modifying user permissions and roles. */
        composable("admin_roles") {
            AdminRoleAssignmentScreen(
                onBack = { navController.popBackStack() },
                application = application
            )
        }

        // =====================
        // PROCTOR SCREENS
        // =====================

        /** Main dashboard for Proctors. */
        composable("proctor_home") {
            ProctorHomeScreen(
                onBack = { navController.popBackStack() },
                onNavigateToAvailability = { navController.navigate("proctor_availability") },
                onNavigateToSchedule = {},
                onNavigateToMessages = { navController.navigate("conversations") },
                onActiveSession = { slotId -> navController.navigate("active_session?slotId=$slotId") }
            )
        }

        /** Specific availability setting screen for the Proctor role. */
        composable("proctor_availability") {
            val user by authViewModel.user.collectAsState()
            var dbUserId by remember { mutableStateOf("") }

            // Fetches the internal database ID for the currently logged-in proctor.
            LaunchedEffect(user?.uid) {
                val uid = user?.uid ?: return@LaunchedEffect
                Firebase.database.reference.child("users")
                    .orderByChild("uuid").equalTo(uid)
                    .addListenerForSingleValueEvent(object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            for (child in snapshot.children) {
                                dbUserId = child.key ?: ""
                                break
                            }
                        }
                        override fun onCancelled(error: DatabaseError) {}
                    })
            }

            ProctorAvailabilityScreen(
                userId = dbUserId,
                onBack = { navController.popBackStack() },
                onSave = { navController.popBackStack() }
            )
        }

        /** Live session view for proctors while overseeing an exam. */
        composable(
            "active_session?slotId={slotId}",
            arguments = listOf(androidx.navigation.navArgument("slotId") { defaultValue = "" })
        ) { backStackEntry ->
            val slotId = backStackEntry.arguments?.getString("slotId") ?: ""
            ActiveSessionScreen(
                slotId = slotId,
                onBack = { navController.popBackStack() },
                onContactFaculty = { navController.navigate("conversations") },
                onEndSession = { navController.popBackStack() }
            )
        }

        /** Faculty view specifically for proctoring-related duties. */
        composable("faculty_proctoring") {
            FacultyProctoringScreen(
                onNavigateToHome = { navController.navigate("faculty_home") },
                onNavigateToMessages = { navController.navigate("conversations") },
                onSetAvailability = { navController.navigate("proctor_availability") },
                onViewSchedule = { navController.navigate("proctor_home") },
                onActiveSession = { slotId -> navController.navigate("active_session?slotId=$slotId") },
                onReviewDeferrals = { navController.navigate("deferrals") }
            )
        }

        /** Screen allowing users to switch between saved profiles/accounts. */
        composable("switch_account") {
            SwitchAccountScreen(
                vm = vm,
                onAccountSwitched = { email, password -> authViewModel.login(email, password, true) },
                onAddAccount = { navController.navigate("signin") { popUpTo(0) { inclusive = true } } },
                onBack = { navController.popBackStack() }
            )
        }

        /** List of all ongoing chat conversations. */
        composable("conversations") {
            val user by authViewModel.user.collectAsState()
            ConversationListScreen(
                currentUserId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                onOpenChat = { otherUserId, otherUserName ->
                    if (otherUserId.isNotBlank()) {
                        val safeName = if (otherUserName.isBlank()) "User" else Uri.encode(otherUserName)
                        navController.navigate("chat/$otherUserId/$safeName")
                    }
                },
                onNewMessage = { navController.navigate("contacts") }
            )
        }

        /** Contact list for starting a new chat. */
        composable("contacts") {
            val user by authViewModel.user.collectAsState()
            ContactsScreen(
                currentUserId = user?.uid ?: "",
                onBack = { navController.popBackStack() },
                onSelectContact = { otherUserId, otherUserName ->
                    if (otherUserId.isNotBlank()) {
                        val safeName = if (otherUserName.isBlank()) "User" else Uri.encode(otherUserName)
                        navController.navigate("chat/$otherUserId/$safeName") {
                            popUpTo("conversations")
                        }
                    }
                }
            )
        }

        /** Real-time chat messaging screen. */
        composable("chat/{otherUserId}/{otherUserName}") { backStackEntry ->
            val user by authViewModel.user.collectAsState()
            val otherUserId = backStackEntry.arguments?.getString("otherUserId") ?: ""
            val otherUserName = backStackEntry.arguments?.getString("otherUserName") ?: ""
            ChatScreen(
                currentUserId = user?.uid ?: "",
                currentUserName = currentUsername,
                otherUserId = otherUserId,
                otherUserName = otherUserName,
                onBack = { navController.popBackStack() }
            )
        }

        /** Admin screen for viewing AI-generated analytics on deferral trends. */
        composable("ai_analytics") {
            AiAnalyticsScreen(onBack = { navController.popBackStack() })
        }

        /** Admin screen to review and manage all deferral requests globally. */
        composable("admin_deferrals") {
            ReviewDeferralsScreen(onBack = { navController.popBackStack() })
        }
    }
}