package com.example.ui.interruption

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.FocusLockApplication
import com.example.MainActivity
import com.example.ui.theme.*
import kotlinx.coroutines.delay

class FocusInterruptionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_REMAINING_MILLIS = "extra_remaining_millis"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPackage = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE) ?: "Restricted App"
        val initialRemaining = intent.getLongExtra(EXTRA_REMAINING_MILLIS, 0L)

        val appName = try {
            val pm = packageManager
            val ai = pm.getApplicationInfo(blockedPackage, 0)
            pm.getApplicationLabel(ai).toString()
        } catch (e: Exception) {
            blockedPackage
        }

        setContent {
            FocusLockTheme(darkTheme = true) {
                FocusInterruptionContent(
                    appName = appName,
                    initialRemainingMillis = initialRemaining,
                    onBackToFocus = {
                        val mainIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        startActivity(mainIntent)
                        finish()
                    },
                    onEmergencyPass = {
                        finish()
                    }
                )
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(mainIntent)
        finish()
    }
}

@Composable
fun FocusInterruptionContent(
    appName: String,
    initialRemainingMillis: Long,
    onBackToFocus: () -> Unit,
    onEmergencyPass: () -> Unit
) {
    val prefsRepo = remember { FocusLockApplication.instance.prefsRepository }
    var currentSession by remember { mutableStateOf(prefsRepo.loadActiveSession()) }
    var remainingMillis by remember { mutableStateOf(initialRemainingMillis) }
    var showEmergencyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val session = prefsRepo.loadActiveSession()
            currentSession = session
            if (!session.isActive) {
                onBackToFocus()
                break
            }
            val remaining = (session.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            remainingMillis = remaining
            if (remaining <= 0) {
                onBackToFocus()
                break
            }
            delay(1000L)
        }
    }

    val minutes = (remainingMillis / 60000L).toInt()
    val seconds = ((remainingMillis % 60000L) / 1000L).toInt()
    val formattedTime = if (minutes > 0) "$minutes min" else "$seconds sec"

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("focus_interruption_screen"),
        color = DarkBg
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBg)
                .safeDrawingPadding()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Lock Icon with glowing ambient container
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(FocusPrimary.copy(alpha = 0.15f))
                        .border(1.dp, FocusPrimary.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(FocusPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Focus Mode Active",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .border(1.dp, DarkSurfaceBorder, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = FocusPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "This app is restricted until your focus session ends.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkTextSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(FocusPrimary.copy(alpha = 0.15f))
                                .border(1.dp, FocusPrimary.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = FocusPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$formattedTime remaining",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Protect your focus and return to your task to achieve your goal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DarkTextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                Button(
                    onClick = onBackToFocus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("back_to_focus_button"),
                    shape = RoundedCornerShape(29.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary, contentColor = Color.White),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "RETURN TO FOCUS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = { showEmergencyDialog = true },
                    modifier = Modifier.testTag("emergency_pass_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = DarkTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Emergency 1-Minute Pass",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextMuted
                    )
                }
            }
        }
    }

    if (showEmergencyDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyDialog = false },
            title = {
                Text("Emergency Pass", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("Do you really need to open $appName urgently? This will give you 1 minute of emergency access before restrictions resume.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmergencyDialog = false
                        onEmergencyPass()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FocusTertiary)
                ) {
                    Text("Grant 1-Min Access", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

