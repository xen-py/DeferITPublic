// UploadExamScreen.kt
package com.gforce.deferit.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.gforce.deferit.database.Database
import com.gforce.deferit.objects.Exam
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * Screen used by Faculty members to upload digital exam materials for proctoring sessions.
 *
 * Professors can:
 * 1. Select from a list of their upcoming exams (dynamically loaded from Firebase).
 * 2. Upload an exam file via the system file picker or by taking a photo.
 * 3. Set specific time limits (hours and minutes) for the exam.
 * 4. Provide special proctoring instructions (e.g., "Open book", "No calculators").
 *
 * The screen handles both Firebase Storage (for the file itself) and Realtime Database
 * (for the metadata including the download URL).
 *
 * @param facultyId The ID of the professor performing the upload.
 * @param onBack Callback to return to the faculty dashboard.
 * @param onSubmit Callback triggered after a successful metadata save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadExamScreen(
    modifier: Modifier = Modifier,
    facultyId: String = "",
    onBack: () -> Unit = {},
    onSubmit: () -> Unit = {}
) {
    val s = rememberScale()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedCourse by remember { mutableStateOf("") }
    var courseDropdownExpanded by remember { mutableStateOf(false) }
    var hours by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var specialInstructions by remember { mutableStateOf("") }
    var uploadedFileName by remember { mutableStateOf<String?>(null) }
    var uploadedFileUri by remember { mutableStateOf<Uri?>(null) }
    var showSuccess by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // State for the dynamically fetched list of courses
    var courses by remember { mutableStateOf<List<String>>(emptyList()) }
    var isCoursesLoading by remember { mutableStateOf(true) }

    // Fetch the specific faculty's upcoming exams on launch
    LaunchedEffect(facultyId) {
        try {
            val uni = Database.getUniversitySimple("Grant MacEwan University")
            val internalId = Database.findUserRobust(facultyId)?.first ?: facultyId
            val today = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.time
            val sdf = java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.US)

            val examNames = uni?.getRooms()
                ?.flatMap { it.getExams() }
                ?.filter { exam ->
                    val isInstructor = exam.getInstructorId() == facultyId || exam.getInstructorId() == internalId
                    val isFuture = try {
                        val examDate = sdf.parse(exam.getDate())
                        examDate != null && !examDate.before(today)
                    } catch (e: Exception) { true }
                    isInstructor && isFuture
                }
                ?.map { it.getName() }
                ?.distinct()
                ?.sorted()
                ?: emptyList()
            courses = examNames
        } finally {
            isCoursesLoading = false
        }
    }

    // Handlers for system file/camera interactions
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoUri != null) {
            uploadedFileUri = tempPhotoUri
            uploadedFileName = "exam_photo_${System.currentTimeMillis()}.jpg"
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Persist URI permission so we can still read it after recomposition
            try {
                context.contentResolver.takePersistableUriPermission(
                    it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            uploadedFileUri = it

            // Safely resolve the display name — wrap in try/catch to prevent crash
            // on devices where the content provider throws after picker returns
            uploadedFileName = try {
                val cursor = context.contentResolver.query(it, null, null, null, null)
                cursor?.use { c ->
                    val nameIndex = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && nameIndex >= 0) c.getString(nameIndex) else null
                } ?: "uploaded_file"
            } catch (e: Exception) {
                errorMessage = "Could not read file: ${e.message ?: "Please try again."}"
                null
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val file = File(context.cacheDir, "exam_photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            tempPhotoUri = uri
            cameraLauncher.launch(uri)
        }
    }

    Scaffold(
        containerColor = Color(0xFF121212)
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = s.dp(24))
        ) {
            Spacer(modifier = Modifier.height(s.dp(16)))

            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(s.dp(8)))
                Text(
                    text = "Upload Exam",
                    color = Color.White,
                    fontSize = s.sp(22),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(s.dp(4)))

            Text(
                text = "Upload an exam file for your proctoring session.",
                color = Color.Gray,
                fontSize = s.sp(13),
                modifier = Modifier.padding(start = s.dp(8))
            )

            Spacer(modifier = Modifier.height(s.dp(28)))

            // Step 1: Course Selection
            SectionLabel("Course")

            Spacer(modifier = Modifier.height(s.dp(8)))

            ExposedDropdownMenuBox(
                expanded = courseDropdownExpanded,
                onExpandedChange = { courseDropdownExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedCourse,
                    onValueChange = {},
                    readOnly = true,
                    placeholder = { Text("Select a course") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(s.dp(16)),
                    colors = examFieldColors(),
                    singleLine = true
                )
                ExposedDropdownMenu(
                    expanded = courseDropdownExpanded,
                    onDismissRequest = { courseDropdownExpanded = false },
                    containerColor = Color(0xFF1E1E1E)
                ) {
                    if (isCoursesLoading) {
                        DropdownMenuItem(
                            text = { Text("Loading courses...", color = Color.Gray) },
                            onClick = {}
                        )
                    } else if (courses.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No courses found", color = Color.Gray) },
                            onClick = {}
                        )
                    } else {
                        courses.forEach { course ->
                            DropdownMenuItem(
                                text = { Text(course, color = Color.White) },
                                onClick = {
                                    selectedCourse = course
                                    courseDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(20)))

            // Step 2: File Upload
            SectionLabel("Exam File")

            Spacer(modifier = Modifier.height(s.dp(8)))

            if (uploadedFileName != null) {
                // View shown after a file is successfully attached
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s.dp(16)))
                        .background(Color(0xFF4CAF50).copy(alpha = 0.1f))
                        .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.3f), RoundedCornerShape(s.dp(16)))
                        .padding(s.dp(16))
                ) {
                    uploadedFileUri?.let { uri ->
                        if (uploadedFileName?.endsWith(".jpg") == true || uploadedFileName?.endsWith(".png") == true) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Exam preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(s.dp(150))
                                    .clip(RoundedCornerShape(s.dp(8))),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(s.dp(12)))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(s.dp(24))
                        )
                        Spacer(modifier = Modifier.width(s.dp(12)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uploadedFileName!!,
                                color = Color.White,
                                fontSize = s.sp(13),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "File attached",
                                color = Color(0xFF4CAF50),
                                fontSize = s.sp(11)
                            )
                        }
                        IconButton(
                            onClick = {
                                uploadedFileName = null
                                uploadedFileUri = null
                            },
                            modifier = Modifier.size(s.dp(24))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove",
                                tint = Color.Gray,
                                modifier = Modifier.size(s.dp(18))
                            )
                        }
                    }
                }
            } else {
                // Cards for choosing upload method
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.dp(12))
                ) {
                    UploadOptionCard(
                        title = "Take Photo",
                        icon = Icons.Filled.CameraAlt,
                        color = Color(0xFF1FA1F4),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            permissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    )
                    UploadOptionCard(
                        title = "Choose File",
                        icon = Icons.Filled.UploadFile,
                        color = Color(0xFF4CAF50),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            filePickerLauncher.launch("*/*")
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(s.dp(20)))

            // Step 3: Timing and Constraints
            SectionLabel("Time Limit")

            Spacer(modifier = Modifier.height(s.dp(8)))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(s.dp(12)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hours,
                    onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() } && (it.toIntOrNull() ?: 0) <= 24) hours = it },
                    placeholder = { Text("0") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(s.dp(16)),
                    colors = examFieldColors(),
                    singleLine = true,
                    suffix = { Text("hrs", color = Color.Gray, fontSize = s.sp(12)) }
                )

                OutlinedTextField(
                    value = minutes,
                    onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() } && (it.toIntOrNull() ?: 0) <= 59) minutes = it },
                    placeholder = { Text("0") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(s.dp(16)),
                    colors = examFieldColors(),
                    singleLine = true,
                    suffix = { Text("min", color = Color.Gray, fontSize = s.sp(12)) }
                )
            }

            Spacer(modifier = Modifier.height(s.dp(20)))

            SectionLabel("Special Instructions")

            Spacer(modifier = Modifier.height(s.dp(4)))

            Text(
                text = "Optional — add any notes for the proctor",
                color = Color.Gray,
                fontSize = s.sp(11),
                modifier = Modifier.padding(start = s.dp(4))
            )

            Spacer(modifier = Modifier.height(s.dp(8)))

            OutlinedTextField(
                value = specialInstructions,
                onValueChange = { specialInstructions = it },
                placeholder = { Text("e.g. No calculators allowed, open book, etc.") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(s.dp(120)),
                shape = RoundedCornerShape(s.dp(16)),
                colors = examFieldColors(),
                maxLines = 5
            )

            Spacer(modifier = Modifier.height(s.dp(24)))

            // Feedback and Actions
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s.dp(12)))
                        .background(Color(0xFFF44336).copy(alpha = 0.15f))
                        .padding(s.dp(12)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorMessage!!,
                        color = Color(0xFFF44336),
                        fontSize = s.sp(14),
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(s.dp(16)))
            }

            if (showSuccess) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s.dp(12)))
                        .background(Color(0xFF4CAF50).copy(alpha = 0.15f))
                        .padding(s.dp(12)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✓ Exam uploaded successfully!",
                        color = Color(0xFF4CAF50),
                        fontSize = s.sp(14),
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(s.dp(16)))
            }

            if (showSuccess) {
                Button(
                    onClick = { onSubmit() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(52)),
                    shape = RoundedCornerShape(s.dp(60)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    Text(text = "Done", fontSize = s.sp(20), fontWeight = FontWeight.Bold, color = Color.White)
                }
            } else {
                Button(
                    onClick = {
                        errorMessage = null
                        isSubmitting = true
                        coroutineScope.launch {
                            try {
                                val durationMinutes = (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)
                                val ref = Database.database.child("exam_uploads").push()
                                val uploadId = ref.key ?: ""

                                // 1. UPLOAD PROCESS: File goes to Storage, then metadata goes to Database
                                val fileUri = uploadedFileUri
                                var downloadUrl = ""
                                if (fileUri != null && uploadId.isNotEmpty()) {
                                    val storageRef = Firebase.storage.reference
                                        .child("exam_uploads/$uploadId/${uploadedFileName ?: "exam_file"}")
                                    try {
                                        val uploadTask = storageRef.putFile(fileUri)
                                        uploadTask.await()
                                        downloadUrl = storageRef.downloadUrl.await().toString()
                                    } catch (e: Exception) {
                                        downloadUrl = "UPLOAD_FAILED: ${e.message}"
                                    }
                                }

                                val uploadData = mapOf(
                                    "id" to uploadId,
                                    "courseCode" to selectedCourse,
                                    "fileName" to (uploadedFileName ?: ""),
                                    "fileUrl" to downloadUrl,
                                    "durationMinutes" to durationMinutes,
                                    "specialInstructions" to specialInstructions,
                                    "uploadedBy" to facultyId,
                                    "timestamp" to System.currentTimeMillis(),
                                    "status" to if (downloadUrl.startsWith("UPLOAD_FAILED")) "METADATA_ONLY" else "UPLOADED"
                                )
                                ref.setValue(uploadData).addOnCompleteListener { task ->
                                    isSubmitting = false
                                    if (task.isSuccessful) {
                                        showSuccess = true
                                    } else {
                                        errorMessage = "Failed to save exam data. Please try again."
                                    }
                                }
                            } catch (e: Exception) {
                                isSubmitting = false
                                errorMessage = "Error: ${e.message}"
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.dp(52)),
                    shape = RoundedCornerShape(s.dp(60)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1FA1F4),
                        disabledContainerColor = Color(0xFF1FA1F4).copy(alpha = 0.4f)
                    ),
                    enabled = selectedCourse.isNotEmpty() && uploadedFileName != null && (hours.isNotEmpty() || minutes.isNotEmpty()) && !isSubmitting
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                    } else {
                        Text(text = "Submit", fontSize = s.sp(20), fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(s.dp(20)))
        }
    }
}

/** Small bold label for form sections. */
@Composable
fun SectionLabel(text: String) {
    val s = rememberScale()
    Text(
        text = text,
        color = Color.White,
        fontSize = s.sp(14),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = s.dp(4))
    )
}

/** Card for choosing between camera and file picker. */
@Composable
fun UploadOptionCard(
    title: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val s = rememberScale()
    Column(
        modifier = modifier
            .height(s.dp(120))
            .clip(RoundedCornerShape(s.dp(16)))
            .background(Color(0xFF1E1E1E))
            .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(s.dp(16)))
            .clickable { onClick() }
            .padding(s.dp(16)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(s.dp(48))
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = color,
                modifier = Modifier.size(s.dp(24))
            )
        }
        Spacer(modifier = Modifier.height(s.dp(10)))
        Text(
            text = title,
            color = Color.White,
            fontSize = s.sp(13),
            fontWeight = FontWeight.Bold
        )
    }
}

/** Reusable colors for form fields in this screen. */
@Composable
fun examFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = Color(0xFF2A2A2A),
    focusedBorderColor = Color(0xFF1FA1F4),
    unfocusedContainerColor = Color(0xFF1E1E1E),
    focusedContainerColor = Color(0xFF1E1E1E),
    unfocusedPlaceholderColor = Color.Gray,
    focusedPlaceholderColor = Color.Gray,
    unfocusedTextColor = Color.White,
    focusedTextColor = Color.White
)

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun UploadExamScreenPreview() {
    val s = rememberScale()
    UploadExamScreen()
}