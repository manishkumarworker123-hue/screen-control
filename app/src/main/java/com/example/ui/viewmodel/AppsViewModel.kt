package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.models.AppCategory
import com.example.data.models.InstalledAppItem
import com.example.data.repository.AppRestrictionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppsUiState(
    val isLoading: Boolean = true,
    val apps: List<InstalledAppItem> = emptyList(),
    val filteredApps: List<InstalledAppItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: AppCategory? = null,
    val restrictedCount: Int = 0
)

class AppsViewModel(
    private val appRestrictionRepository: AppRestrictionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppsUiState())
    val uiState: StateFlow<AppsUiState> = _uiState.asStateFlow()

    init {
        loadApps()
    }

    fun loadApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val allApps = appRestrictionRepository.getInstalledApps()
            val restrictedCount = allApps.count { it.isRestricted }
            _uiState.update { state ->
                val filtered = filterApps(allApps, state.searchQuery, state.selectedCategory)
                state.copy(
                    isLoading = false,
                    apps = allApps,
                    filteredApps = filtered,
                    restrictedCount = restrictedCount
                )
            }
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { state ->
            val filtered = filterApps(state.apps, query, state.selectedCategory)
            state.copy(searchQuery = query, filteredApps = filtered)
        }
    }

    fun setCategoryFilter(category: AppCategory?) {
        _uiState.update { state ->
            val filtered = filterApps(state.apps, state.searchQuery, category)
            state.copy(selectedCategory = category, filteredApps = filtered)
        }
    }

    fun toggleAppRestriction(app: InstalledAppItem) {
        if (app.isEssential) return // Protect essential emergency & phone features

        viewModelScope.launch {
            val newRestricted = !app.isRestricted
            appRestrictionRepository.updateAppRestriction(
                packageName = app.packageName,
                appName = app.appName,
                isRestricted = newRestricted,
                isStudyAllowed = app.isStudyAllowed,
                category = app.category.name
            )

            _uiState.update { state ->
                val updatedList = state.apps.map {
                    if (it.packageName == app.packageName) it.copy(isRestricted = newRestricted) else it
                }
                val filtered = filterApps(updatedList, state.searchQuery, state.selectedCategory)
                state.copy(
                    apps = updatedList,
                    filteredApps = filtered,
                    restrictedCount = updatedList.count { it.isRestricted }
                )
            }
        }
    }

    fun toggleStudyAllowed(app: InstalledAppItem) {
        viewModelScope.launch {
            val newStudyAllowed = !app.isStudyAllowed
            appRestrictionRepository.updateAppRestriction(
                packageName = app.packageName,
                appName = app.appName,
                isRestricted = app.isRestricted,
                isStudyAllowed = newStudyAllowed,
                category = app.category.name
            )

            _uiState.update { state ->
                val updatedList = state.apps.map {
                    if (it.packageName == app.packageName) it.copy(isStudyAllowed = newStudyAllowed) else it
                }
                val filtered = filterApps(updatedList, state.searchQuery, state.selectedCategory)
                state.copy(apps = updatedList, filteredApps = filtered)
            }
        }
    }

    fun selectAll(restrict: Boolean) {
        viewModelScope.launch {
            appRestrictionRepository.setAllRestricted(restrict, _uiState.value.apps)
            _uiState.update { state ->
                val updatedList = state.apps.map {
                    if (it.isEssential) it else it.copy(isRestricted = restrict)
                }
                val filtered = filterApps(updatedList, state.searchQuery, state.selectedCategory)
                state.copy(
                    apps = updatedList,
                    filteredApps = filtered,
                    restrictedCount = updatedList.count { it.isRestricted }
                )
            }
        }
    }

    fun applyPreset(presetName: String) {
        viewModelScope.launch {
            val currentApps = _uiState.value.apps
            val updated = currentApps.map { app ->
                if (app.isEssential) {
                    app.copy(isRestricted = false)
                } else {
                    val restrict = when (presetName) {
                        "SOCIAL_GAMES" -> app.category == AppCategory.SOCIAL || app.category == AppCategory.GAMES
                        "ENTERTAINMENT_ONLY" -> app.category == AppCategory.ENTERTAINMENT || app.category == AppCategory.SOCIAL || app.category == AppCategory.GAMES
                        "ALL_NON_ESSENTIAL" -> !app.isEssential
                        else -> app.isRestricted
                    }
                    app.copy(isRestricted = restrict)
                }
            }

            for (app in updated) {
                appRestrictionRepository.updateAppRestriction(
                    packageName = app.packageName,
                    appName = app.appName,
                    isRestricted = app.isRestricted,
                    isStudyAllowed = app.isStudyAllowed,
                    category = app.category.name
                )
            }

            _uiState.update { state ->
                val filtered = filterApps(updated, state.searchQuery, state.selectedCategory)
                state.copy(
                    apps = updated,
                    filteredApps = filtered,
                    restrictedCount = updated.count { it.isRestricted }
                )
            }
        }
    }

    private fun filterApps(
        apps: List<InstalledAppItem>,
        query: String,
        category: AppCategory?
    ): List<InstalledAppItem> {
        return apps.filter { app ->
            val matchesQuery = query.isBlank() || app.appName.contains(query, ignoreCase = true) || app.packageName.contains(query, ignoreCase = true)
            val matchesCategory = category == null || app.category == category
            matchesQuery && matchesCategory
        }
    }
}
