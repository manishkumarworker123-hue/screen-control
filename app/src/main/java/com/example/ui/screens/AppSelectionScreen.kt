package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AppCategory
import com.example.data.models.InstalledAppItem
import com.example.ui.components.AppItemRow
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSelectionScreen(
    appsUiState: AppsUiState,
    onSearchChanged: (String) -> Unit,
    onCategorySelected: (AppCategory?) -> Unit,
    onToggleRestricted: (InstalledAppItem) -> Unit,
    onToggleStudyAllowed: (InstalledAppItem) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onApplyPreset: (String) -> Unit,
    onRefreshApps: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isStudyModeTab by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("app_selection_back_button")
                        ) {
                            Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (isStudyModeTab) "Study Mode Apps" else "Restricted Apps",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isStudyModeTab) "Configure allowed study tools" else "${appsUiState.restrictedCount} apps selected for blocking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshApps,
                        modifier = Modifier.testTag("refresh_apps_button")
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh Apps List")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("app_selection_screen"),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // Mode Tab Switcher: Standard vs Study Mode Configuration
            item {
                TabRow(
                    selectedTabIndex = if (isStudyModeTab) 1 else 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[if (isStudyModeTab) 1 else 0]),
                            color = FocusPrimary,
                            height = 3.dp
                        )
                    }
                ) {
                    Tab(
                        selected = !isStudyModeTab,
                        onClick = { isStudyModeTab = false },
                        text = {
                            Text(
                                text = "Standard Blocking",
                                fontWeight = if (!isStudyModeTab) FontWeight.Bold else FontWeight.Normal,
                                color = if (!isStudyModeTab) FocusPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                    Tab(
                        selected = isStudyModeTab,
                        onClick = { isStudyModeTab = true },
                        text = {
                            Text(
                                text = "Study Mode Allowed",
                                fontWeight = if (isStudyModeTab) FontWeight.Bold else FontWeight.Normal,
                                color = if (isStudyModeTab) FocusPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            }

            // Search Bar (Mobile Styled Rounded Pill)
            item {
                OutlinedTextField(
                    value = appsUiState.searchQuery,
                    onValueChange = onSearchChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .testTag("app_search_field"),
                    placeholder = { Text("Search installed applications...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = FocusPrimary)
                    },
                    trailingIcon = {
                        if (appsUiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChanged("") }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = FocusPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
                    )
                )
            }

            // Quick Presets & Select All / Clear All (Tactile Pills)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSelectAll(true) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CleanBlueContainer, contentColor = CleanBlueContent),
                            modifier = Modifier.testTag("select_all_apps_button")
                        ) {
                            Text("Select All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onSelectAll(false) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("clear_all_apps_button")
                        ) {
                            Text("Clear All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Presets Menu
                    var showPresetsMenu by remember { mutableStateOf(false) }
                    Box {
                        FilledTonalButton(
                            onClick = { showPresetsMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("presets_menu_button")
                        ) {
                            Icon(imageVector = Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Presets", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        DropdownMenu(
                            expanded = showPresetsMenu,
                            onDismissRequest = { showPresetsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Social Media & Games Only") },
                                onClick = {
                                    onApplyPreset("SOCIAL_GAMES")
                                    showPresetsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("All Entertainment & Social") },
                                onClick = {
                                    onApplyPreset("ENTERTAINMENT_ONLY")
                                    showPresetsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("All Non-Essential Apps") },
                                onClick = {
                                    onApplyPreset("ALL_NON_ESSENTIAL")
                                    showPresetsMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Category Chips Row (Horizontal Scroll)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = appsUiState.selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text("All Apps (${appsUiState.apps.size})") },
                        shape = RoundedCornerShape(12.dp)
                    )

                    AppCategory.values().forEach { cat ->
                        val count = appsUiState.apps.count { it.category == cat }
                        if (count > 0) {
                            FilterChip(
                                selected = appsUiState.selectedCategory == cat,
                                onClick = {
                                    onCategorySelected(if (appsUiState.selectedCategory == cat) null else cat)
                                },
                                label = { Text("${cat.displayName} ($count)") },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
            }

            // Apps List
            if (appsUiState.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = FocusPrimary)
                    }
                }
            } else if (appsUiState.filteredApps.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No apps found matching your search.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(appsUiState.filteredApps, key = { it.packageName }) { app ->
                    AppItemRow(
                        app = app,
                        onToggleRestricted = onToggleRestricted,
                        onToggleStudyAllowed = onToggleStudyAllowed,
                        isStudyModeScreen = isStudyModeTab
                    )
                }
            }
        }
    }
}

