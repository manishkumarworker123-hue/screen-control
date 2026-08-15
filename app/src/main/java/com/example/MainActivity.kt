package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.service.PermissionHelper
import com.example.ui.components.SessionCompleteDialog
import com.example.ui.components.SharePreviewDialog
import com.example.ui.navigation.Screen
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.*
import com.example.util.ShareContentBuilder

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val app = application as FocusLockApplication
            val context = LocalContext.current

            // ViewModels
            val focusViewModel = remember {
                FocusViewModel(
                    focusRepository = app.focusRepository,
                    appRestrictionRepository = app.appRestrictionRepository,
                    prefsRepository = app.prefsRepository
                )
            }

            val appsViewModel = remember {
                AppsViewModel(appRestrictionRepository = app.appRestrictionRepository)
            }

            val statsViewModel = remember {
                StatsViewModel(
                    context = context,
                    statsRepository = app.statsRepository,
                    appRestrictionRepository = app.appRestrictionRepository,
                    focusRepository = app.focusRepository,
                    prefsRepository = app.prefsRepository
                )
            }

            val scheduleViewModel = remember {
                ScheduleViewModel(scheduleRepository = app.scheduleRepository)
            }

            val settingsViewModel = remember {
                SettingsViewModel(
                    context = context,
                    prefsRepository = app.prefsRepository,
                    focusRepository = app.focusRepository
                )
            }

            val coachViewModel = remember {
                CoachViewModel(context = context)
            }

            val settingsUiState by settingsViewModel.uiState.collectAsState()
            val focusUiState by focusViewModel.uiState.collectAsState()
            val appsUiState by appsViewModel.uiState.collectAsState()
            val statsUiState by statsViewModel.uiState.collectAsState()
            val scheduleUiState by scheduleViewModel.uiState.collectAsState()

            // Dark Mode handling
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settingsUiState.darkMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> systemDark
            }

            FocusLockTheme(darkTheme = isDark) {
                FocusLockApp(
                    focusViewModel = focusViewModel,
                    appsViewModel = appsViewModel,
                    statsViewModel = statsViewModel,
                    scheduleViewModel = scheduleViewModel,
                    settingsViewModel = settingsViewModel,
                    coachViewModel = coachViewModel,
                    focusUiState = focusUiState,
                    appsUiState = appsUiState,
                    statsUiState = statsUiState,
                    scheduleUiState = scheduleUiState,
                    settingsUiState = settingsUiState
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh permissions when returning from system settings
        (application as? FocusLockApplication)?.let {
            // Permission status will update via SettingsViewModel if triggered
        }
    }
}

@Composable
fun FocusLockApp(
    focusViewModel: FocusViewModel,
    appsViewModel: AppsViewModel,
    statsViewModel: StatsViewModel,
    scheduleViewModel: ScheduleViewModel,
    settingsViewModel: SettingsViewModel,
    coachViewModel: CoachViewModel,
    focusUiState: FocusUiState,
    appsUiState: AppsUiState,
    statsUiState: StatsUiState,
    scheduleUiState: ScheduleUiState,
    settingsUiState: SettingsUiState
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current

    var showCompletionShareDialog by remember { mutableStateOf(false) }

    // Session completion dialog
    if (focusUiState.isSessionCompleteDialogVisible) {
        SessionCompleteDialog(
            durationMinutes = focusUiState.lastCompletedDurationMinutes,
            onDone = {
                focusViewModel.dismissCompletionDialog()
                statsViewModel.loadStatistics()
            },
            onStartAnother = {
                focusViewModel.dismissCompletionDialog()
                statsViewModel.loadStatistics()
                navController.navigate("start_flow")
            },
            onShareResult = {
                showCompletionShareDialog = true
            }
        )
    }

    if (showCompletionShareDialog) {
        val shareText = ShareContentBuilder.buildSessionCompleteShareText(
            durationMinutes = focusUiState.lastCompletedDurationMinutes,
            modeName = focusUiState.selectedMode.title,
            restrictedAppsCount = focusUiState.selectedAppsCount
        )
        SharePreviewDialog(
            title = "Share Session Result",
            shareText = shareText,
            onDismiss = { showCompletionShareDialog = false }
        )
    }

    val showBottomBar = currentRoute in Screen.bottomNavItems.map { it.route }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bottom_nav_bar"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp
                ) {
                    Screen.bottomNavItems.forEach { screen ->
                        val selected = currentRoute == screen.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != screen.route) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) screen.selectedIcon else screen.unselectedIcon,
                                    contentDescription = screen.title
                                )
                            },
                            label = {
                                Text(
                                    text = screen.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = FocusPrimary,
                                selectedTextColor = FocusPrimary,
                                indicatorColor = CleanBlueContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_tab_${screen.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // Home Destination
            composable(Screen.Home.route) {
                HomeScreen(
                    focusUiState = focusUiState,
                    settingsUiState = settingsUiState,
                    coachViewModel = coachViewModel,
                    statsUiState = statsUiState,
                    onStartFocusClicked = { navController.navigate("start_flow") },
                    onQuickStart = { minutes ->
                        focusViewModel.setDuration(minutes)
                        focusViewModel.startFocusSession()
                        navController.navigate("active_focus")
                    },
                    onNavigateToActiveFocus = { navController.navigate("active_focus") },
                    onNavigateToApps = { navController.navigate(Screen.Apps.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onOpenPermissions = {
                        PermissionHelper.openUsageAccessSettings(context)
                        PermissionHelper.openAccessibilitySettings(context)
                    }
                )
            }

            // Focus (Start Session) Tab
            composable(Screen.Focus.route) {
                if (focusUiState.activeSession.isActive) {
                    ActiveFocusScreen(
                        focusUiState = focusUiState,
                        onPauseSession = { focusViewModel.pauseSession() },
                        onResumeSession = { focusViewModel.resumeSession() },
                        onStartBreak = { focusViewModel.startBreak() },
                        onEndSessionEarly = { focusViewModel.endSessionEarly() },
                        onNavigateBack = { navController.navigate(Screen.Home.route) }
                    )
                } else {
                    StartFocusFlowScreen(
                        focusUiState = focusUiState,
                        appsUiState = appsUiState,
                        onDurationSelected = { focusViewModel.setDuration(it) },
                        onModeSelected = { focusViewModel.setFocusMode(it) },
                        onToggleAppRestricted = { appsViewModel.toggleAppRestriction(it) },
                        onStartConfirmed = {
                            focusViewModel.startFocusSession()
                            navController.navigate("active_focus") {
                                popUpTo(Screen.Home.route)
                            }
                        },
                        onBack = { navController.navigate(Screen.Home.route) }
                    )
                }
            }

            // Apps Destination
            composable(Screen.Apps.route) {
                AppSelectionScreen(
                    appsUiState = appsUiState,
                    onSearchChanged = { appsViewModel.setSearchQuery(it) },
                    onCategorySelected = { appsViewModel.setCategoryFilter(it) },
                    onToggleRestricted = { appsViewModel.toggleAppRestriction(it) },
                    onToggleStudyAllowed = { appsViewModel.toggleStudyAllowed(it) },
                    onSelectAll = { appsViewModel.selectAll(it) },
                    onApplyPreset = { appsViewModel.applyPreset(it) },
                    onRefreshApps = { appsViewModel.loadApps() },
                    onNavigateBack = { navController.navigateUp() }
                )
            }

            // Statistics Tab
            composable(Screen.Stats.route) {
                StatisticsScreen(
                    statsUiState = statsUiState,
                    onDeleteSession = { statsViewModel.deleteSession(it) },
                    onClearHistory = { statsViewModel.clearAllHistory() },
                    onRefreshStats = { statsViewModel.loadStatistics() },
                    onStartFocusClicked = { navController.navigate("start_flow") },
                    onToggleAppRestriction = {
                        statsViewModel.toggleAppRestrictionFromStats(it)
                        appsViewModel.loadApps()
                    }
                )
            }

            // Schedules Tab
            composable(Screen.Schedules.route) {
                SchedulesScreen(
                    scheduleUiState = scheduleUiState,
                    onOpenCreateDialog = { scheduleViewModel.openCreateDialog() },
                    onCloseCreateDialog = { scheduleViewModel.closeCreateDialog() },
                    onCreateSchedule = { name, days, hour, min, duration, mode ->
                        scheduleViewModel.createSchedule(name, days, hour, min, duration, mode)
                    },
                    onOpenEditDialog = { scheduleViewModel.openEditDialog(it) },
                    onCloseEditDialog = { scheduleViewModel.closeEditDialog() },
                    onUpdateSchedule = { scheduleViewModel.updateSchedule(it) },
                    onToggleSchedule = { schedule, isEnabled ->
                        scheduleViewModel.toggleSchedule(schedule, isEnabled)
                    },
                    onDeleteSchedule = { scheduleViewModel.deleteSchedule(it) }
                )
            }

            // Settings Tab
            composable(Screen.Settings.route) {
                SettingsScreen(
                    settingsUiState = settingsUiState,
                    focusUiState = focusUiState,
                    appsUiState = appsUiState,
                    onDefaultDurationChanged = { settingsViewModel.setDefaultDuration(it) },
                    onDefaultModeChanged = { settingsViewModel.setDefaultMode(it) },
                    onDailyGoalChanged = { settingsViewModel.setDailyGoal(it) },
                    onPomodoroFocusChanged = { settingsViewModel.setPomodoroFocus(it) },
                    onPomodoroBreakChanged = { settingsViewModel.setPomodoroBreak(it) },
                    onSoundToggled = { settingsViewModel.setSoundEnabled(it) },
                    onVibrationToggled = { settingsViewModel.setVibrationEnabled(it) },
                    onDarkModeChanged = { settingsViewModel.setDarkMode(it) },
                    onClearHistory = {
                        settingsViewModel.clearHistory()
                        statsViewModel.loadStatistics()
                    },
                    onResetAllData = {
                        settingsViewModel.resetAllData()
                        statsViewModel.loadStatistics()
                        appsViewModel.loadApps()
                    },
                    onRefreshPermissions = { settingsViewModel.refreshPermissions() },
                    onNavigateToApps = { navController.navigate(Screen.Apps.route) }
                )
            }

            // Dedicated Flow: Start Focus Workflow
            composable("start_flow") {
                StartFocusFlowScreen(
                    focusUiState = focusUiState,
                    appsUiState = appsUiState,
                    onDurationSelected = { focusViewModel.setDuration(it) },
                    onModeSelected = { focusViewModel.setFocusMode(it) },
                    onToggleAppRestricted = { appsViewModel.toggleAppRestriction(it) },
                    onStartConfirmed = {
                        focusViewModel.startFocusSession()
                        navController.navigate("active_focus") {
                            popUpTo(Screen.Home.route)
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            // Dedicated View: Active Focus Screen
            composable("active_focus") {
                ActiveFocusScreen(
                    focusUiState = focusUiState,
                    onPauseSession = { focusViewModel.pauseSession() },
                    onResumeSession = { focusViewModel.resumeSession() },
                    onStartBreak = { focusViewModel.startBreak() },
                    onEndSessionEarly = { focusViewModel.endSessionEarly() },
                    onNavigateBack = { navController.navigate(Screen.Home.route) }
                )
            }
        }
    }
}
