package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.FocusScheduleEntity
import com.example.data.repository.ScheduleRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ScheduleUiState(
    val schedules: List<FocusScheduleEntity> = emptyList(),
    val isCreateDialogOpen: Boolean = false,
    val isEditDialogOpen: Boolean = false,
    val selectedScheduleForEdit: FocusScheduleEntity? = null
)

class ScheduleViewModel(
    private val scheduleRepository: ScheduleRepository
) : ViewModel() {

    private val _isCreateDialogOpen = MutableStateFlow(false)
    private val _isEditDialogOpen = MutableStateFlow(false)
    private val _selectedForEdit = MutableStateFlow<FocusScheduleEntity?>(null)

    val uiState: StateFlow<ScheduleUiState> = combine(
        scheduleRepository.allSchedulesFlow,
        _isCreateDialogOpen,
        _isEditDialogOpen,
        _selectedForEdit
    ) { schedules, isCreateOpen, isEditOpen, selectedEdit ->
        ScheduleUiState(
            schedules = schedules,
            isCreateDialogOpen = isCreateOpen,
            isEditDialogOpen = isEditOpen,
            selectedScheduleForEdit = selectedEdit
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ScheduleUiState()
    )

    fun openCreateDialog() {
        _isCreateDialogOpen.value = true
    }

    fun closeCreateDialog() {
        _isCreateDialogOpen.value = false
    }

    fun openEditDialog(schedule: FocusScheduleEntity) {
        _selectedForEdit.value = schedule
        _isEditDialogOpen.value = true
    }

    fun closeEditDialog() {
        _isEditDialogOpen.value = false
        _selectedForEdit.value = null
    }

    fun createSchedule(
        name: String,
        daysOfWeekCsv: String,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int,
        mode: String = "STANDARD"
    ) {
        viewModelScope.launch {
            scheduleRepository.addSchedule(
                name = name.ifBlank { "Focus Session" },
                daysOfWeekCsv = daysOfWeekCsv.ifBlank { "1,2,3,4,5" },
                startHour = startHour,
                startMinute = startMinute,
                durationMinutes = durationMinutes,
                mode = mode
            )
            _isCreateDialogOpen.value = false
        }
    }

    fun updateSchedule(schedule: FocusScheduleEntity) {
        viewModelScope.launch {
            scheduleRepository.updateSchedule(schedule)
            closeEditDialog()
        }
    }

    fun toggleSchedule(schedule: FocusScheduleEntity, isEnabled: Boolean) {
        viewModelScope.launch {
            scheduleRepository.toggleSchedule(schedule, isEnabled)
        }
    }

    fun deleteSchedule(schedule: FocusScheduleEntity) {
        viewModelScope.launch {
            scheduleRepository.deleteSchedule(schedule)
            closeEditDialog()
        }
    }
}
