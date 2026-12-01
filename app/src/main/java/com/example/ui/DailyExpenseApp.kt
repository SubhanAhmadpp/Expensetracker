package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.ui.components.AddEditExpenseSheet
import com.example.ui.components.CategoryEditorDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DailyExpenseTheme
import com.example.ui.viewmodel.ExpenseViewModel
import kotlinx.coroutines.flow.collectLatest

enum class AppTab {
    DASHBOARD,
    REPORTS,
    CATEGORIES,
    SETTINGS
}

private data class NavTabItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun DailyExpenseApp(
    viewModel: ExpenseViewModel,
    onRequestExportPdf: (filterLabel: String) -> Unit = {},
    onRequestExportCsv: (filterLabel: String) -> Unit = {},
    onRequestBackup: () -> Unit = {},
    onRequestRestore: () -> Unit = {},
    pendingRestoreJson: String? = null,
    onConsumeRestoreDialog: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = stringsFor(state.settings.language)
    val layoutDirection = if (state.settings.language == AppLanguage.UR) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showQuickAddCategoryDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler { currentTab = AppTab.DASHBOARD }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppStrings provides strings
    ) {
        DailyExpenseTheme(
            themeMode = state.settings.themeMode,
            language = state.settings.language
        ) {
            val navItems = listOf(
                NavTabItem(
                    AppTab.DASHBOARD,
                    strings.navDashboard,
                    Icons.Filled.Dashboard,
                    Icons.Outlined.Dashboard,
                    "nav_dashboard"
                ),
                NavTabItem(
                    AppTab.REPORTS,
                    strings.navReports,
                    Icons.Filled.Assessment,
                    Icons.Outlined.Assessment,
                    "nav_reports"
                ),
                NavTabItem(
                    AppTab.CATEGORIES,
                    strings.navCategories,
                    Icons.Filled.Category,
                    Icons.Outlined.Category,
                    "nav_categories"
                ),
                NavTabItem(
                    AppTab.SETTINGS,
                    strings.navSettings,
                    Icons.Filled.Settings,
                    Icons.Outlined.Settings,
                    "nav_settings"
                )
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    floatingActionButton = {
                        if (currentTab == AppTab.DASHBOARD) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingExpense = null
                                    showExpenseSheet = true
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(strings.addExpense) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_expense")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar {
                                navItems.forEach { item ->
                                    val selected = currentTab == item.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = item.tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                navItems.forEach { item ->
                                    val selected = currentTab == item.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = item.tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        when (currentTab) {
                            AppTab.DASHBOARD -> {
                                DashboardScreen(
                                    state = state,
                                    onPeriodChange = viewModel::setDashboardPeriod,
                                    onBarModeChange = viewModel::setBarChartMode,
                                    onCategoryClick = { catKey ->
                                        viewModel.filterReportsByCategory(catKey)
                                        currentTab = AppTab.REPORTS
                                    },
                                    onViewAllReports = { currentTab = AppTab.REPORTS },
                                    onEditExpense = { expense ->
                                        editingExpense = expense
                                        showExpenseSheet = true
                                    },
                                    onDeleteExpense = { expense -> deletingExpense = expense },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            AppTab.REPORTS -> {
                                ReportsScreen(
                                    state = state,
                                    onDateFilterChange = viewModel::setDateFilter,
                                    onCategoryFilterChange = viewModel::setCategoryFilter,
                                    onExportPdf = onRequestExportPdf,
                                    onExportCsv = onRequestExportCsv,
                                    onAddExpense = {
                                        editingExpense = null
                                        showExpenseSheet = true
                                    },
                                    onEditExpense = { expense ->
                                        editingExpense = expense
                                        showExpenseSheet = true
                                    },
                                    onDeleteExpense = { expense -> deletingExpense = expense },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            AppTab.CATEGORIES -> {
                                CategoriesScreen(
                                    state = state,
                                    onAddCategory = { name, color, icon, done ->
                                        viewModel.addCustomCategory(name, color, icon, done)
                                    },
                                    onRenameCategory = { key, name, color, icon, done ->
                                        viewModel.renameCategory(key, name, color, icon, done)
                                    },
                                    onDeleteCategory = viewModel::deleteCustomCategory,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            AppTab.SETTINGS -> {
                                SettingsScreen(
                                    state = state,
                                    onLanguageChange = viewModel::setLanguage,
                                    onThemeChange = viewModel::setThemeMode,
                                    onCurrencyChange = viewModel::setCurrency,
                                    onBackupClick = onRequestBackup,
                                    onRestoreClick = onRequestRestore,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (showExpenseSheet) {
                AddEditExpenseSheet(
                    editingExpense = editingExpense,
                    categories = state.categories,
                    currencyCode = state.settings.currencyCode,
                    language = state.settings.language,
                    onDismiss = {
                        showExpenseSheet = false
                        editingExpense = null
                    },
                    onQuickAddCategory = { showQuickAddCategoryDialog = true },
                    onSave = { amountText, category, fallbackKey, fallbackName, dateEpochDay, note ->
                        val target = editingExpense
                        if (target == null) {
                            val chosen = category ?: state.categories.first()
                            viewModel.addExpense(
                                amountText = amountText,
                                category = chosen,
                                dateEpochDay = dateEpochDay,
                                note = note,
                                onSuccess = {
                                    showExpenseSheet = false
                                    editingExpense = null
                                }
                            )
                        } else {
                            viewModel.updateExpense(
                                expenseId = target.id,
                                amountText = amountText,
                                category = category,
                                fallbackCategoryKey = fallbackKey,
                                fallbackCategoryName = fallbackName,
                                dateEpochDay = dateEpochDay,
                                note = note,
                                onSuccess = {
                                    showExpenseSheet = false
                                    editingExpense = null
                                }
                            )
                        }
                    }
                )
            }

            if (showQuickAddCategoryDialog) {
                CategoryEditorDialog(
                    editingCategory = null,
                    onDismiss = { showQuickAddCategoryDialog = false },
                    onConfirm = { name, colorHex, iconKey ->
                        viewModel.addCustomCategory(name, colorHex, iconKey) {
                            showQuickAddCategoryDialog = false
                        }
                    }
                )
            }

            deletingExpense?.let { target ->
                ConfirmDeleteDialog(
                    title = strings.confirmDeleteTitle,
                    message = strings.confirmDeleteExpenseMessage,
                    confirmLabel = strings.delete,
                    onConfirm = {
                        viewModel.deleteExpense(target.id)
                        deletingExpense = null
                    },
                    onDismiss = { deletingExpense = null }
                )
            }

            if (pendingRestoreJson != null) {
                AlertDialog(
                    onDismissRequest = onConsumeRestoreDialog,
                    title = { Text(strings.restoreModeTitle) },
                    text = { Text(strings.restoreModeMessage) },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.restoreFromBackup(pendingRestoreJson, replaceExisting = true)
                                onConsumeRestoreDialog()
                            }
                        ) {
                            Text(strings.restoreReplace)
                        }
                    },
                    dismissButton = {
                        OutlinedButton(
                            onClick = {
                                viewModel.restoreFromBackup(pendingRestoreJson, replaceExisting = false)
                                onConsumeRestoreDialog()
                            }
                        ) {
                            Text(strings.restoreMerge)
                        }
                    }
                )
            }
        }
    }
}
