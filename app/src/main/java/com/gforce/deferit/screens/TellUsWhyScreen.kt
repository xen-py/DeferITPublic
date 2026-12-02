package com.gforce.deferit.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.gforce.deferit.viewmodel.DeferralViewModel
import com.gforce.deferit.viewmodel.SubmissionStatus
import java.io.File
import com.gforce.deferit.objects.Notification

private val WhyBg            = Color(0xFF121212)
private val WhyCard          = Color(0xB3272727)
private val WhyAccent        = Color(0xFF1FA1F4)
private val WhyTextPrimary   = Color(0xFFFFFFFF)
private val WhyTextSecondary = Color(0xFF888888)
private val WhyProgressBg    = Color(0xFF2A2A2A)
private val WhyBackButton    = Color(0xFF2A2A2A)

/**
 * Screen used by students to provide justification and supporting documents for a deferral request.
 *
 * This is the final step in the deferral request process. It handles:
 * - Selecting a reason category.
 * - Inputting detailed justification text.
 * - Uploading supporting documents (files or camera captures).
 * - Submitting the final request to the backend.
 * - Displaying success/error feedback via overlays.
 *
 * @param vm The [DeferralViewModel] managing the deferral request state.
 * @param studentId The ID of the student submitting the request.
 * @param courseCode The code of the course being deferred.
 * @param currentStep Current step index for the progress indicator.
 * @param totalSteps Total number of steps in the request flow.
 * @param proctorId Optional ID of the proctor associated with the request.
 * @param onNext Callback triggered when the request is successfully submitted.
 * @param onBack Callback to navigate back to the previous step.
 */
@Suppress("SpellCheckingInspection")
@Composable
fun TellUsWhyScreen(
    vm: DeferralViewModel = viewModel(),
    studentId: String = "",
    courseCode: String = "CMPT 395",
    currentStep: Int = 3,
    totalSteps: Int = 4,
    proctorId: String = "",
    onNext: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val s = rememberScale()
    var selectedTab      by remember { mutableIntStateOf(1) }
    var reasonText       by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var uploadedFileName by remember { mutableStateOf<String?>(null) }
    var uploadedFileUri  by remember { mutableStateOf<Uri?>(null) }
    var tempPhotoUri     by remember { mutableStateOf<Uri?>(null) }

    val context = LocalContext.current

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoUri != null) {
            uploadedFileUri = tempPhotoUri
            uploadedFileName = "photo_${System.currentTimeMillis()}.jpg"
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            uploadedFileUri = it
            val cursor = context.contentResolver.query(it, null, null, null, null)
            val nameIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            cursor?.moveToFirst()
            uploadedFileName = if (nameIndex != null && nameIndex >= 0) cursor.getString(nameIndex) else "uploaded_file"
            cursor?.close()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val file = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            tempPhotoUri = uri
            cameraLauncher.launch(uri)
        }
    }

    val submissionStatus by vm.submissionStatus.collectAsState()

    LaunchedEffect(submissionStatus) {
        if (submissionStatus is SubmissionStatus.Success) {
            vm.sendSuccessNotificationToProctor()
            vm.sendSuccessNotificationToStudent(studentId)
        }
    }

    if (submissionStatus is SubmissionStatus.Success) {
        SubmissionSuccessScreen(onReturnHome = { onNext() })
        return
    }

    if (submissionStatus is SubmissionStatus.Error) {
        TellUsWhyStatusOverlay(status = submissionStatus, onDismiss = { vm.resetStatus() })
    }

    val categories = listOf("Medical", "Religious", "Bereavement", "Emergency", "Other")

    Scaffold(
        containerColor = WhyBg,
        bottomBar = {
            Box(modifier = Modifier.alpha(0.5f)) {
                BottomNavigationBar(selectedTab = selectedTab, onTabSelected = { selectedTab = it })
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = s.dp(20))
                    .padding(bottom = s.dp(100))
            ) {
                Spacer(modifier = Modifier.height(s.dp(48)))

                // Top Bar
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(s.dp(32)).clickable { onBack() }.drawBehind { drawWhyBackArrow() })
                    Spacer(modifier = Modifier.width(s.dp(8)))
                    Text(text = courseCode, color = WhyTextPrimary, fontSize = s.sp(22), fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // Step Indicator
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(text = "$currentStep of $totalSteps Steps", color = WhyTextSecondary, fontSize = s.sp(13))
                    Spacer(modifier = Modifier.height(s.dp(8)))
                    Box(modifier = Modifier.fillMaxWidth().height(s.dp(3)).clip(RoundedCornerShape(2.dp)).background(WhyProgressBg)) {
                        Box(modifier = Modifier.fillMaxWidth(currentStep.toFloat() / totalSteps.toFloat()).height(s.dp(3)).clip(RoundedCornerShape(2.dp)).background(WhyAccent))
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(28)))

                // Category Selection
                Text(text = "Select Category?", color = WhyTextPrimary, fontSize = s.sp(18), fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(s.dp(12)))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(s.dp(8))) {
                    items(categories) { category ->
                        val isSelected = category == selectedCategory
                        Surface(
                            modifier = Modifier.clickable { selectedCategory = category },
                            shape = RoundedCornerShape(s.dp(20)),
                            color = if (isSelected) WhyAccent else WhyCard,
                            border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                        ) {
                            Text(text = category, color = WhyTextPrimary, modifier = Modifier.padding(horizontal = s.dp(16), vertical = s.dp(8)), fontSize = s.sp(13))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // Additional Details
                Text(text = "Additional Details", color = WhyTextPrimary, fontSize = s.sp(16), fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(s.dp(14)))
                Box(
                    modifier = Modifier.fillMaxWidth().height(s.dp(140)).clip(RoundedCornerShape(s.dp(12))).background(WhyCard).padding(s.dp(14))
                ) {
                    if (reasonText.isEmpty()) {
                        Text(text = "Provide any extra context here...", color = WhyTextSecondary, fontSize = s.sp(14))
                    }
                    BasicTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        textStyle = TextStyle(color = WhyTextPrimary, fontSize = s.sp(14)),
                        cursorBrush = SolidColor(WhyAccent),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(s.dp(24)))

                // Documents
                Text(text = "Documents?", color = WhyTextPrimary, fontSize = s.sp(18), fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(s.dp(16)))

                if (uploadedFileName != null) {
                    // File attached view
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(s.dp(16)))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.1f))
                            .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.3f), RoundedCornerShape(s.dp(16)))
                            .padding(s.dp(16))
                    ) {
                        // Photo preview
                        uploadedFileUri?.let { uri ->
                            if (uploadedFileName?.endsWith(".jpg") == true || uploadedFileName?.endsWith(".png") == true) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Document preview",
                                    modifier = Modifier.fillMaxWidth().height(s.dp(150)).clip(RoundedCornerShape(s.dp(8))),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.height(s.dp(12)))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.Description, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(s.dp(24)))
                            Spacer(modifier = Modifier.width(s.dp(12)))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = uploadedFileName!!, color = WhyTextPrimary, fontSize = s.sp(13), fontWeight = FontWeight.Bold)
                                Text(text = "File attached", color = Color(0xFF4CAF50), fontSize = s.sp(11))
                            }
                            IconButton(
                                onClick = { uploadedFileName = null; uploadedFileUri = null },
                                modifier = Modifier.size(s.dp(24))
                            ) {
                                Icon(imageVector = Icons.Filled.Close, contentDescription = "Remove", tint = Color.Gray, modifier = Modifier.size(s.dp(18)))
                            }
                        }
                    }
                } else {
                    // Upload cards
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(s.dp(12))) {
                        Column(
                            modifier = Modifier.weight(1f).height(s.dp(120)).clip(RoundedCornerShape(s.dp(16))).background(Color(0xFF1E1E1E)).border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(s.dp(16))).clickable { filePickerLauncher.launch("*/*") }.padding(s.dp(16)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(modifier = Modifier.size(s.dp(48)).clip(CircleShape).background(WhyAccent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                Box(modifier = Modifier.size(s.dp(24)).drawBehind { drawUploadIcon(WhyAccent) })
                            }
                            Spacer(modifier = Modifier.height(s.dp(10)))
                            Text(text = "Choose File", color = WhyTextPrimary, fontSize = s.sp(13), fontWeight = FontWeight.Bold)
                        }
                        Column(
                            modifier = Modifier.weight(1f).height(s.dp(120)).clip(RoundedCornerShape(s.dp(16))).background(Color(0xFF1E1E1E)).border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(s.dp(16))).clickable { permissionLauncher.launch(android.Manifest.permission.CAMERA) }.padding(s.dp(16)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(modifier = Modifier.size(s.dp(48)).clip(CircleShape).background(Color(0xFF4CAF50).copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                Box(modifier = Modifier.size(s.dp(24)).drawBehind { drawCaptureIcon(Color(0xFF4CAF50)) })
                            }
                            Spacer(modifier = Modifier.height(s.dp(10)))
                            Text(text = "Take Photo", color = WhyTextPrimary, fontSize = s.sp(13), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(s.dp(20)))
            }

            // Pinned Back + Next
            val isLoading = submissionStatus is SubmissionStatus.Loading
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = s.dp(20)).padding(bottom = s.dp(24)),
                horizontalArrangement = Arrangement.spacedBy(s.dp(12))
            ) {
                Box(
                    modifier = Modifier.weight(1f).height(s.dp(54)).clip(RoundedCornerShape(s.dp(14))).background(WhyBackButton).clickable(enabled = !isLoading) { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Back", color = WhyTextPrimary, fontSize = s.sp(16), fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier.weight(1f).height(s.dp(54)).clip(RoundedCornerShape(s.dp(14)))
                        .background(if (selectedCategory.isNotEmpty() && !isLoading) WhyAccent else WhyAccent.copy(alpha = 0.4f))
                        .clickable(enabled = selectedCategory.isNotEmpty() && !isLoading) {
                            vm.setReason(selectedCategory, reasonText, uploadedFileUri, uploadedFileName ?: "")
                            vm.submitRequest(studentId)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(s.dp(24)))
                    else Text(text = "Next", color = WhyTextPrimary, fontSize = s.sp(16), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Overlay dialog to show the status of the deferral request submission.
 *
 * @param status The [SubmissionStatus] to display.
 * @param onDismiss Callback to dismiss the overlay and reset the status.
 */
@Composable
private fun TellUsWhyStatusOverlay(status: SubmissionStatus, onDismiss: () -> Unit) {
    val s = rememberScale()
    val (title, message, color) = when (status) {
        is SubmissionStatus.Success -> Triple("Success", status.message, Color(0xFF4CAF50))
        is SubmissionStatus.Error   -> Triple("Error",   status.message, Color(0xFFF44336))
        else -> Triple("", "", Color.Transparent)
    }
    if (title.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Color(0xFF1E1E1E),
            title = { Text(title, color = color, fontWeight = FontWeight.Bold) },
            text  = { Text(message, color = Color.White) },
            confirmButton = {
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = color)) {
                    Text("OK", color = Color.White)
                }
            }
        )
    }
}

/** Draws a custom back arrow on a Canvas. */
private fun DrawScope.drawWhyBackArrow() {
    val color = Color(0xFFFFFFFF)
    val cx = size.width / 2f; val cy = size.height / 2f
    val s = 6.dp.toPx(); val sw = 2.2.dp.toPx()
    drawLine(color, Offset(cx + s * 0.4f, cy - s * 0.6f), Offset(cx - s * 0.4f, cy), sw)
    drawLine(color, Offset(cx - s * 0.4f, cy), Offset(cx + s * 0.4f, cy + s * 0.6f), sw)
}

/** Draws an upload arrow icon on a Canvas. */
private fun DrawScope.drawUploadIcon(color: Color) {
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f; val cy = size.height / 2f
    val s = size.minDimension * 0.35f
    drawLine(color, Offset(cx, cy + s), Offset(cx, cy - s * 0.3f), sw)
    drawLine(color, Offset(cx - s * 0.5f, cy - s * 0.3f + s * 0.5f), Offset(cx, cy - s * 0.3f), sw)
    drawLine(color, Offset(cx + s * 0.5f, cy - s * 0.3f + s * 0.5f), Offset(cx, cy - s * 0.3f), sw)
    drawLine(color, Offset(cx - s * 0.7f, cy + s), Offset(cx + s * 0.7f, cy + s), sw)
}

/** Draws a camera icon on a Canvas. */
private fun DrawScope.drawCaptureIcon(color: Color) {
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f; val cy = size.height / 2f
    val r = size.minDimension * 0.3f
    drawCircle(color, r, Offset(cx, cy), style = Stroke(sw))
    drawRoundRect(color, Offset(cx - size.minDimension * 0.45f, cy - size.minDimension * 0.32f), Size(size.minDimension * 0.9f, size.minDimension * 0.65f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, showSystemUi = true)
@Composable
fun TellUsWhyScreenPreview() {
    val s = rememberScale()
    TellUsWhyScreen()
}