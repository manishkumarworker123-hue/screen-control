package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AppCategory
import com.example.data.models.FocusMode
import com.example.data.models.InstalledAppItem
import com.example.service.PermissionHelper
import com.example.ui.components.AppItemRow
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppsUiState
import com.example.ui.viewmodel.FocusUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartFocusFlowScreen(
    focusUiState: FocusUiState,
    appsUiState: AppsUiState,
    onDurationSelected: (Int) -> Unit,
    onModeSelected: (FocusMode) -> Unit,
    onToggleAppRestricted: (InstalledAppItem) -> Unit,
    onStartConfirmed: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(1) } // 1: Duration, 2: Apps, 3: Confirmation
    var customDurationMinutes by remember { mutableStateOf(focusUiState.selectedDurationMinutes) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var showNotReadyDialog by remember { mutableStateOf(false) }

    var hasAccessibility by remember { mutableStateOf(PermissionHelper.isAccessibilityServiceEnabled(context)) }
    var hasUsageAccess by remember { mutableStateOf(PermissionHelper.isUsageAccessGranted(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            hasAccessibility = PermissionHelper.isAccessibilityServiceEnabled(context)
            hasUsageAccess = PermissionHelper.isUsageAccessGranted(context)
            delay(2000L)
        }
    }

    val isPermissionReady = hasAccessibility || hasUsageAccess
    val standardDurations = listOf(15, 25, 45, 50, 60, 120)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when (step) {
                                1 -> "Choose Duration"
                                2 -> "Apps to Restrict"
                                else -> "Ready to Focus?"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Step $step of 3",
                            style = MaterialTheme.typography.bodySmall,
                            color = FocusPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (step > 1) step-- else onBack()
                        },
                        modifier = Modifier.testTag("start_flow_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                color = Color.Transparent
            ) {
                Button(
                    onClick = {
                        if (step < 3) {
                            step++
                        } else {
                            if (!isPermissionReady) {
                                showNotReadyDialog = true
                            } else {
                                onStartConfirmed()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("start_flow_next_button"),
                    shape = RoundedCornerShape(29.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                ) {
                    Text(
                        text = if (step < 3) "CONTINUE" else "START FOCUS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (step < 3) Icons.Default.ArrowForward else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                }
            }
        }
    ) { innerPadding ->
        when (step) {
            1 -> {
                // Step 1: Duration & Mode Selection
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Text(
                            text = "How long do you want to protect your focus?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            standardDurations.chunked(2).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    row.forEach { mins ->
                                        val isSelected = focusUiState.selectedDurationMinutes == mins
                                        val label = if (mins >= 60) "${mins / 60} ${if (mins == 60) "hour" else "hours"}" else "$mins min"

                                        Card(
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    1.dp,
                                                    if (isSelected) FocusPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                                    RoundedCornerShape(20.dp)
                                                )
                                                .clickable { onDurationSelected(mins) }
                                                .testTag("duration_option_$mins"),
                                            shape = RoundedCornerShape(20.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = if (isSelected) FocusPrimary else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 18.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Custom Duration Card
                            val isCustomSelected = !standardDurations.contains(focusUiState.selectedDurationMinutes)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isCustomSelected) FocusPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable { showCustomDurationDialog = true }
                                    .testTag("duration_custom"),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isCustomSelected) FocusPrimary else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isCustomSelected) "Custom (${focusUiState.selectedDurationMinutes} min)" else "Custom Duration",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Custom Duration",
                                        tint = if (isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Focus Mode",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FocusMode.values().forEach { mode ->
                                val isSelected = focusUiState.selectedMode == mode
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            if (isSelected) FocusPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .clickable { onModeSelected(mode) }
                                        .testTag("mode_option_${mode.name}"),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) CleanBlueContainer else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { onModeSelected(mode) },
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = FocusPrimary,
                                                unselectedColor = MaterialTheme.colorScheme.outline
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = mode.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = mode.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }

            2 -> {
                // Step 2: Apps to Restrict
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                ) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            Text(
                                text = "Select which distracting apps should be restricted during this session.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${appsUiState.restrictedCount} apps selected",
                                style = MaterialTheme.typography.labelLarge,
                                color = FocusPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    items(appsUiState.apps) { app ->
                        AppItemRow(
                            app = app,
                            onToggleRestricted = onToggleAppRestricted
                        )
                    }

                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }

            3 -> {
                // Step 3: Ready to Focus Confirmation
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .clip(CircleShape)
                            .background(CleanBlueContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = FocusPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "READY TO FOCUS?",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = (-0.5).sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Your selected distracting apps will be restricted for the entire duration.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f), RoundedCornerShape(22.dp)),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Duration", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val d = focusUiState.selectedDurationMinutes
                                Text(
                                    if (d >= 60) "${d / 60} Hour${if (d > 60) "s" else ""}" else "$d Minutes",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Mode", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(focusUiState.selectedMode.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Restricted Apps", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${appsUiState.restrictedCount} Apps", fontWeight = FontWeight.Bold, color = FocusPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDurationDialog) {
        var sliderVal by remember { mutableStateOf(customDurationMinutes.toFloat()) }
        AlertDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            title = { Text("Custom Duration", fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${sliderVal.toInt()} Minutes",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = FocusPrimary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        valueRange = 5f..180f,
                        steps = 34
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = sliderVal.toInt()
                        customDurationMinutes = mins
                        onDurationSelected(mins)
                        showCustomDurationDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary)
                ) {
                    Text("Set Duration")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDurationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNotReadyDialog) {
        AlertDialog(
            onDismissRequest = { showNotReadyDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Focus Lock Isn't Ready", fontWeight = FontWeight.ExtraBold)
                }
            },
            text = {
                Text(
                    text = "Complete the required Android setup before starting Focus Mode. Focus Lock needs permission to detect and restrict selected distracting apps in real-time.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotReadyDialog = false
                        PermissionHelper.openAccessibilitySettings(context)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary),
                    modifier = Modifier.testTag("complete_setup_button")
                ) {
                    Text("COMPLETE SETUP", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotReadyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

