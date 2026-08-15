package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.FocusMode
import com.example.service.PermissionHelper
import com.example.ui.components.CountdownCircle
import com.example.ui.components.FocusLockLogoIcon
import com.example.ui.theme.*
import com.example.ui.viewmodel.FocusUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveFocusScreen(
    focusUiState: FocusUiState,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onStartBreak: () -> Unit,
    onEndSessionEarly: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeSession = focusUiState.activeSession
    var showEndEarlyDialog by remember { mutableStateOf(false) }

    var hasAccessibility by remember { mutableStateOf(PermissionHelper.isAccessibilityServiceEnabled(context)) }
    var hasUsageAccess by remember { mutableStateOf(PermissionHelper.isUsageAccessGranted(context)) }

    // Recheck permissions periodically to reflect real capability state
    LaunchedEffect(Unit) {
        while (true) {
            hasAccessibility = PermissionHelper.isAccessibilityServiceEnabled(context)
            hasUsageAccess = PermissionHelper.isUsageAccessGranted(context)
            delay(2000L)
        }
    }

    val isRestrictionCapabilityActive = hasAccessibility || hasUsageAccess
    val displayRestrictedCount = if (isRestrictionCapabilityActive) activeSession.restrictedAppsCount else 0

    val totalDurationMillis = activeSession.targetDurationMinutes * 60 * 1000L
    val targetMins = activeSession.targetDurationMinutes
    val sessionDurationText = if (targetMins >= 60) {
        val h = targetMins / 60
        val m = targetMins % 60
        if (m > 0) "${h}h ${m}m session" else "${h} hour session"
    } else {
        "$targetMins min session"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FocusLockLogoIcon(size = 36.dp, iconSize = 20.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Focus Lock",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("active_focus_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Minimize to Home")
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (activeSession.isPaused) MaterialTheme.colorScheme.error.copy(alpha = 0.15f) else CleanBlueContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (activeSession.isPaused) "PAUSED" else activeSession.mode.title.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (activeSession.isPaused) MaterialTheme.colorScheme.error else FocusPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("active_focus_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. FOCUS MODE ACTIVE Header Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (activeSession.isBreakActive) CleanRoseContainer else CleanBlueContainer)
                        .border(
                            1.dp,
                            if (activeSession.isBreakActive) FocusSecondary.copy(alpha = 0.3f) else FocusPrimary.copy(alpha = 0.3f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (activeSession.isBreakActive) FocusSecondary else FocusPrimary)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (activeSession.isBreakActive) "POMODORO BREAK ACTIVE" else "FOCUS MODE ACTIVE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (activeSession.isBreakActive) CleanRoseContent else CleanBlueContent,
                        letterSpacing = 1.2.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (activeSession.isBreakActive) "Rest your eyes and recharge." else "Distractions locked • Deep focus protection",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2. Large Visual Centerpiece: Countdown Circle Timer
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                CountdownCircle(
                    remainingMillis = focusUiState.remainingMillis,
                    totalDurationMillis = totalDurationMillis,
                    isPaused = activeSession.isPaused,
                    isBreak = activeSession.isBreakActive,
                    size = 280.dp,
                    strokeWidth = 14.dp
                )
            }

            // 3. Below: Apps Restricted & Session Duration Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f), RoundedCornerShape(24.dp))
                    .testTag("session_info_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Restricted Apps
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = if (isRestrictionCapabilityActive) FocusPrimary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$displayRestrictedCount ${if (displayRestrictedCount == 1) "app" else "apps"}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "restricted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    )

                    // Session Duration
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = FocusTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sessionDurationText,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (activeSession.mode == FocusMode.POMODORO) "Cycle ${activeSession.currentPomodoroCycle}/${activeSession.totalPomodoroCycles}" else "target session",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Permission Warning Banner if Android capability not yet enabled
            if (!isRestrictionCapabilityActive && activeSession.restrictedAppsCount > 0) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("permission_required_active_session_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Permission Alert",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Permission Required",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Complete Android permission setup to activate app restriction.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { PermissionHelper.openAccessibilitySettings(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .testTag("enable_permission_active_session_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("ENABLE PERMISSION", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 4. Primary State: Stay Focused & Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Primary Action Button (Pause / Resume / Stay Focused)
                if (activeSession.isPaused) {
                    Button(
                        onClick = onResumeSession,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("resume_session_button"),
                        shape = RoundedCornerShape(29.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary, contentColor = Color.White),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("RESUME FOCUS", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Stay Focused Calm Indicator / Pause Button
                        Button(
                            onClick = onPauseSession,
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .testTag("pause_session_button"),
                            shape = RoundedCornerShape(29.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary, contentColor = Color.White),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("STAY FOCUSED", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                        }

                        if (activeSession.mode == FocusMode.POMODORO && !activeSession.isBreakActive) {
                            Button(
                                onClick = onStartBreak,
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(58.dp)
                                    .testTag("start_break_button"),
                                shape = RoundedCornerShape(29.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = FocusSecondary, contentColor = Color.White)
                            ) {
                                Icon(imageVector = Icons.Default.Coffee, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("BREAK", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                // Secondary Action: End Session
                TextButton(
                    onClick = { showEndEarlyDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("end_session_early_button")
                ) {
                    Text(
                        text = "End Session",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showEndEarlyDialog) {
        AlertDialog(
            onDismissRequest = { showEndEarlyDialog = false },
            title = { Text("End Session Early?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("Are you sure you want to end this focus session? Completed minutes so far will be saved to your statistics.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndEarlyDialog = false
                        onEndSessionEarly()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("End Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndEarlyDialog = false }) {
                    Text("Keep Focusing", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
