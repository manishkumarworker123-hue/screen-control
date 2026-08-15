package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.FocusScheduleEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ScheduleUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulesScreen(
    scheduleUiState: ScheduleUiState,
    onOpenCreateDialog: () -> Unit,
    onCloseCreateDialog: () -> Unit,
    onOpenEditDialog: (FocusScheduleEntity) -> Unit,
    onCloseEditDialog: () -> Unit,
    onCreateSchedule: (name: String, daysCsv: String, startHour: Int, startMin: Int, durationMins: Int, mode: String) -> Unit,
    onUpdateSchedule: (FocusScheduleEntity) -> Unit,
    onToggleSchedule: (FocusScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (FocusScheduleEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Focus Schedules",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Automate distraction shielding",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenCreateDialog,
                containerColor = FocusPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(20.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .padding(bottom = 80.dp)
                    .testTag("add_schedule_fab")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Schedule")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("schedules_screen"),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f), RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CleanBlueContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = null,
                                tint = FocusPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Automate your daily study blocks. Focus Lock will notify you and automatically restrict distractions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            if (scheduleUiState.schedules.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.EventNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No scheduled routines yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap the + button to schedule study or work blocks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(scheduleUiState.schedules, key = { it.id }) { schedule ->
                    ScheduleItemCard(
                        schedule = schedule,
                        onToggle = { onToggleSchedule(schedule, it) },
                        onClick = { onOpenEditDialog(schedule) }
                    )
                }
            }
        }
    }

    if (scheduleUiState.isCreateDialogOpen) {
        ScheduleFormDialog(
            title = "New Focus Schedule",
            initialName = "Study Routine",
            initialDays = setOf(1, 2, 3, 4, 5), // Mon-Fri
            initialHour = 19,
            initialMinute = 0,
            initialDuration = 120,
            onDismiss = onCloseCreateDialog,
            onConfirm = { name, daysCsv, hour, min, dur ->
                onCreateSchedule(name, daysCsv, hour, min, dur, "STANDARD")
            }
        )
    }

    if (scheduleUiState.isEditDialogOpen && scheduleUiState.selectedScheduleForEdit != null) {
        val editing = scheduleUiState.selectedScheduleForEdit
        val initialDays = editing.daysOfWeekCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

        ScheduleFormDialog(
            title = "Edit Schedule",
            initialName = editing.name,
            initialDays = initialDays,
            initialHour = editing.startHour,
            initialMinute = editing.startMinute,
            initialDuration = editing.durationMinutes,
            isEditing = true,
            onDismiss = onCloseEditDialog,
            onDelete = { onDeleteSchedule(editing) },
            onConfirm = { name, daysCsv, hour, min, dur ->
                onUpdateSchedule(
                    editing.copy(
                        name = name,
                        daysOfWeekCsv = daysCsv,
                        startHour = hour,
                        startMinute = min,
                        durationMinutes = dur
                    )
                )
            }
        )
    }
}

@Composable
private fun ScheduleItemCard(
    schedule: FocusScheduleEntity,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val timeStr = formatTime12h(schedule.startHour, schedule.startMinute)
    val endHour = (schedule.startHour + (schedule.startMinute + schedule.durationMinutes) / 60) % 24
    val endMin = (schedule.startMinute + schedule.durationMinutes) % 60
    val endTimeStr = formatTime12h(endHour, endMin)

    val dayNames = formatDays(schedule.daysOfWeekCsv)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .testTag("schedule_card_${schedule.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schedule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "$timeStr – $endTimeStr (${schedule.durationMinutes} min)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = FocusPrimary
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = dayNames,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClick) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Switch(
                    checked = schedule.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = FocusPrimary
                    ),
                    modifier = Modifier.testTag("schedule_switch_${schedule.id}")
                )
            }
        }
    }
}

@Composable
private fun ScheduleFormDialog(
    title: String,
    initialName: String,
    initialDays: Set<Int>,
    initialHour: Int,
    initialMinute: Int,
    initialDuration: Int,
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (name: String, daysCsv: String, hour: Int, min: Int, duration: Int) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedDays by remember { mutableStateOf(initialDays) }
    var hour by remember { mutableStateOf(initialHour) }
    var minute by remember { mutableStateOf(initialMinute) }
    var durationMins by remember { mutableStateOf(initialDuration) }

    val daysLabels = listOf("M" to 1, "T" to 2, "W" to 3, "T" to 4, "F" to 5, "S" to 6, "S" to 7)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Active Days", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    daysLabels.forEach { (label, dayNum) ->
                        val isSelected = selectedDays.contains(dayNum)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedDays = if (isSelected) selectedDays - dayNum else selectedDays + dayNum
                            },
                            label = { Text(label, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Start Time: ${formatTime12h(hour, minute)}", fontWeight = FontWeight.Medium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(9 to 0, 14 to 0, 19 to 0, 20 to 30).forEach { (h, m) ->
                        FilledTonalButton(
                            onClick = { hour = h; minute = m },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(formatTime12h(h, m), fontSize = 11.sp)
                        }
                    }
                }

                Text("Duration: $durationMins min", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 45, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = durationMins == mins,
                            onClick = { durationMins = mins },
                            label = { Text("${mins}m") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val daysCsv = selectedDays.sorted().joinToString(",")
                    onConfirm(name, daysCsv, hour, minute, durationMins)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FocusPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (isEditing && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

private fun formatTime12h(hour: Int, min: Int): String {
    val amPm = if (hour >= 12) "PM" else "AM"
    val h = if (hour % 12 == 0) 12 else hour % 12
    return String.format(Locale.getDefault(), "%d:%02d %s", h, min, amPm)
}

private fun formatDays(csv: String): String {
    val set = csv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    return when {
        set == setOf(1, 2, 3, 4, 5, 6, 7) -> "Every day"
        set == setOf(1, 2, 3, 4, 5) -> "Mon – Fri (Weekdays)"
        set == setOf(6, 7) -> "Sat – Sun (Weekends)"
        else -> {
            val names = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
            names.filter { set.contains(it.first) }.joinToString(", ") { it.second }
        }
    }
}

