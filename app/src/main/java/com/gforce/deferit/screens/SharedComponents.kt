package com.gforce.deferit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gforce.deferit.viewmodel.SubmissionStatus
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import com.google.firebase.database.database

/**
 * Types of icons used to represent different academic subjects.
 */
enum class ClassIconType { COMPUTER, PHYSICS, BIOLOGY, CHEMISTRY }

/**
 * A shared bottom navigation bar used across various screens in the application.
 *
 * @param selectedTab The index of the currently active tab.
 * @param onTabSelected Callback invoked when a new tab is tapped.
 */
@Composable
fun BottomNavigationBar(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    val s = rememberScale()
    NavigationBar(
        containerColor = Color(0xFF1E1E1E),
        tonalElevation = 0.dp
    ) {
        val tabs = listOf("Home", "Search", "Messages")
        tabs.forEachIndexed { index, label ->
            val isSelected = index == selectedTab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(index) },
                icon = {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) s.dp(40) else s.dp(24))
                            .then(
                                if (isSelected) Modifier.background(
                                    color = Color(0xFF1FA1F4),
                                    shape = CircleShape
                                ) else Modifier
                            )
                            .drawBehind { drawNavIcon(index, isSelected) }
                    )
                },
                label = {
                    Text(
                        text = label,
                        color = if (isSelected) Color(0xFF1FA1F4) else Color(0xFF888888),
                        fontSize = s.sp(11),
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = Color.Transparent
                )
            )
        }
    }
}

/**
 * Draws a stylized academic subject icon on a Canvas.
 *
 * @param type The [ClassIconType] determining the shape (e.g., atom for Physics, hexagon for Chemistry).
 * @param alpha Opacity level for the icon.
 */
fun DrawScope.drawClassIcon(type: ClassIconType, alpha: Float = 1f) {
    val nodeColor = Color(0xFF4A90D9).copy(alpha = alpha)
    val lineColor = Color(0xFF2A5A8A).copy(alpha = alpha)
    val nodeRadius = 5.dp.toPx()
    val sw = 1.5.dp.toPx()
    val cx = size.width / 2f
    val cy = size.height / 2f

    when (type) {
        ClassIconType.COMPUTER -> {
            val nodes = listOf(
                Offset(cx - 20.dp.toPx(), cy - 10.dp.toPx()),
                Offset(cx + 15.dp.toPx(), cy - 15.dp.toPx()),
                Offset(cx, cy + 10.dp.toPx()),
                Offset(cx - 15.dp.toPx(), cy + 18.dp.toPx())
            )
            for (i in 0 until nodes.size - 1) drawLine(lineColor, nodes[i], nodes[i + 1], sw)
            nodes.forEach { drawCircle(nodeColor, nodeRadius * 0.7f, it) }
        }
        ClassIconType.PHYSICS -> {
            val orbitNodes = listOf(
                Offset(cx, cy - 22.dp.toPx()),
                Offset(cx + 20.dp.toPx(), cy + 10.dp.toPx()),
                Offset(cx - 20.dp.toPx(), cy + 10.dp.toPx())
            )
            drawCircle(lineColor, 18.dp.toPx(), Offset(cx, cy), style = Stroke(sw))
            drawCircle(nodeColor, nodeRadius, Offset(cx, cy))
            orbitNodes.forEach {
                drawLine(lineColor, Offset(cx, cy), it, sw)
                drawCircle(nodeColor, nodeRadius * 0.8f, it)
            }
        }
        ClassIconType.BIOLOGY -> {
            val nodes = listOf(
                Offset(cx - 18.dp.toPx(), cy - 18.dp.toPx()),
                Offset(cx + 12.dp.toPx(), cy - 8.dp.toPx()),
                Offset(cx - 8.dp.toPx(), cy + 5.dp.toPx()),
                Offset(cx + 18.dp.toPx(), cy + 18.dp.toPx()),
                Offset(cx - 12.dp.toPx(), cy + 20.dp.toPx())
            )
            for (i in 0 until nodes.size - 1) drawLine(lineColor, nodes[i], nodes[i + 1], sw)
            nodes.forEach { drawCircle(nodeColor, nodeRadius * 0.6f, it) }
        }
        ClassIconType.CHEMISTRY -> {
            val hex = (0 until 6).map { i ->
                val angle = Math.toRadians((60.0 * i) - 30.0)
                Offset(
                    cx + 20.dp.toPx() * cos(angle).toFloat(),
                    cy + 20.dp.toPx() * sin(angle).toFloat()
                )
            }
            for (i in hex.indices) drawLine(lineColor, hex[i], hex[(i + 1) % hex.size], sw)
            hex.forEach { drawCircle(nodeColor, nodeRadius * 0.65f, it) }
            drawCircle(nodeColor, nodeRadius * 0.5f, Offset(cx, cy))
        }
    }
}

/**
 * Draws a navigation icon (Home, Search, or Messages) on a Canvas.
 *
 * @param index The index of the icon (0: Home, 1: Search, 2: Messages).
 * @param isSelected Whether the icon is in its active state.
 */
fun DrawScope.drawNavIcon(index: Int, isSelected: Boolean) {
    val color = if (isSelected) Color.White else Color(0xFF888888)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = 7.dp.toPx()
    val sw = 2.2.dp.toPx()

    when (index) {
        0 -> {
            drawLine(color, Offset(cx - s, cy + s * 0.1f), Offset(cx, cy - s * 0.9f), sw)
            drawLine(color, Offset(cx, cy - s * 0.9f), Offset(cx + s, cy + s * 0.1f), sw)
            drawRect(color, Offset(cx - s * 0.6f, cy + s * 0.1f), Size(s * 1.2f, s * 1.1f), style = Stroke(sw))
        }
        1 -> {
            drawCircle(color, s * 0.65f, Offset(cx - s * 0.15f, cy - s * 0.15f), style = Stroke(sw))
            drawLine(color, Offset(cx + s * 0.3f, cy + s * 0.3f), Offset(cx + s, cy + s), sw)
        }
        2 -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - s, cy - s),
                size = Size(s * 1.8f, s * 1.5f),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(sw)
            )
            drawLine(color, Offset(cx - s + 2.dp.toPx(), cy + s * 0.5f), Offset(cx - s - 2.dp.toPx(), cy + s), sw)
            val dotR = sw * 0.7f
            val dotY = cy - s * 0.25f
            drawCircle(color, dotR, Offset(cx - s * 0.45f, dotY))
            drawCircle(color, dotR, Offset(cx + s * 0.05f, dotY))
            drawCircle(color, dotR, Offset(cx + s * 0.55f, dotY))
            drawRoundRect(
                color = color,
                topLeft = Offset(cx + s * 0.15f, cy + s * 0.1f),
                size = Size(s * 1.1f, s * 0.85f),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = Stroke(sw * 0.85f)
            )
        }
    }
}

/** Draws a white back arrow icon on a Canvas. */
fun DrawScope.drawSharedBackArrow() {
    val color = Color(0xFFFFFFFF)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val s = 6.dp.toPx()
    val sw = 2.2.dp.toPx()
    drawLine(color, Offset(cx + s * 0.4f, cy - s * 0.6f), Offset(cx - s * 0.4f, cy), sw)
    drawLine(color, Offset(cx - s * 0.4f, cy), Offset(cx + s * 0.4f, cy + s * 0.6f), sw)
}

/**
 * A popup dialog that displays success or error feedback for deferral submissions.
 *
 * @param status The [SubmissionStatus] to display. If Idle or Loading, nothing is shown.
 * @param onDismiss Callback to close the dialog.
 */
@Composable
fun StatusOverlay(status: SubmissionStatus?, onDismiss: () -> Unit) {
    val s = rememberScale()
    if (status == null || status == SubmissionStatus.Idle || status == SubmissionStatus.Loading) return

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA1F4))) {
                Text("Dismiss")
            }
        },
        containerColor = Color(0xFF1E1E1E),
        title = {
            Text(
                text = if (status is SubmissionStatus.Success) "Success!" else "Error",
                color = if (status is SubmissionStatus.Success) Color.Green else Color.Red,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val msg = when (status) {
                is SubmissionStatus.Success -> status.message
                is SubmissionStatus.Error -> status.message
                else -> ""
            }
            Text(text = msg, color = Color.White)
        }
    )
}

/**
 * A circular icon displaying the user's initials.
 *
 * @param initials The initials to display (e.g., "JD").
 * @param size The diameter of the icon in DP.
 * @param onClick Triggered when the icon is tapped.
 */
@Composable
fun ProfileInitialsIcon(
    initials: String,
    modifier: Modifier = Modifier,
    size: Int = 36,
    onClick: () -> Unit = {}
) {
    val s = rememberScale()
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(0xFF1FA1F4))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.uppercase().take(2).ifEmpty { "?" },
            color = Color.White,
            fontSize = (size / 2.5).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Composable that reactively fetches and remembers the current user's initials from the database.
 *
 * @return A string containing the user's first and last initials.
 */
@Composable
fun rememberUserInitials(): String {
    val s = rememberScale()
    var initials by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (uid.isNotEmpty()) {
            com.google.firebase.Firebase.database.reference.child("users")
                .orderByChild("uuid").equalTo(uid)
                .addListenerForSingleValueEvent(object : com.google.firebase.database.ValueEventListener {
                    override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                        for (child in snapshot.children) {
                            val first = child.child("first").getValue(String::class.java) ?: ""
                            val last = child.child("last").getValue(String::class.java) ?: ""
                            initials = "${first.firstOrNull() ?: ""}${last.firstOrNull() ?: ""}"
                            break
                        }
                    }
                    override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
                })
        }
    }

    return initials
}