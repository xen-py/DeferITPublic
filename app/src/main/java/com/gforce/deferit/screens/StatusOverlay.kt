package com.gforce.deferit.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.gforce.deferit.viewmodel.SubmissionStatus

/**
 * A reusable dialog overlay used to display the final result of a deferral submission.
 * 
 * It dynamically changes its title and color based on whether the operation was
 * a "Success" or an "Error", and displays the message provided by the [SubmissionStatus].
 * 
 * @param status The current [SubmissionStatus] object.
 * @param onDismiss Callback invoked when the user acknowledges the dialog.
 */
@Composable
fun StatusOverlay(status: SubmissionStatus, onDismiss: () -> Unit) {
    val s = rememberScale()
    val (title, message, color) = when (status) {
        is SubmissionStatus.Success -> Triple("Success", status.message, Color(0xFF4CAF50))
        is SubmissionStatus.Error -> Triple("Error", status.message, Color(0xFFF44336))
        else -> Triple("", "", Color.Transparent)
    }

    if (title.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Color(0xFF1E1E1E),
            title = { Text(title, color = color, fontWeight = FontWeight.Bold) },
            text = { Text(message, color = Color.White) },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = color)
                ) {
                    Text("OK", color = Color.White)
                }
            }
        )
    }
}
