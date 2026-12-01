package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.ThemeMode
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.RepoResult
import com.example.domain.BarChartMode
import com.example.domain.DashboardPeriod
import com.example.domain.DashboardSummary
import com.example.domain.DateFilter
import com.example.domain.DateHelper
import com.example.domain.ExpenseFilterEngine
import com.example.domain.FilteredReportSummary
import com.example.domain.ReportFilterState
import com.example.localization.stringsFor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExpenseAppUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val categories: List<CategoryEntity> = emptyList(),
    val allExpenses: List<ExpenseEntity> = emptyList(),
    val dashboardPeriod: DashboardPeriod = DashboardPeriod.THIS_MONTH,
    val barChartMode: BarChartMode = BarChartMode.BY_DAY,
    val dashboardSummary: DashboardSummary = DashboardSummary(
        todayTotal = 0.0,
        monthTotal = 0.0,
        activePeriodTotal = 0.0,
        categoryCards = emptyList(),
        pieSlices = emptyList(),
        dailyBars = emptyList(),
        monthlyBars = emptyList(),
        recentExpenses = emptyList()
    ),
    val reportFilter: ReportFilterState = ReportFilterState(),
    val reportSummary: FilteredReportSummary = FilteredReportSummary(
        entries = emptyList(),
        grandTotal = 0.0,
        categoryTotals = emptyList()
    ),
    val reportFilterCategories: List<Pair<String, String>> = emptyList()
)

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    private val settingsRepository: SettingsRepository,
    private val todayProvider: () -> Long = { DateHelper.todayEpochDay() }
) : ViewModel() {

    private val dashboardPeriodFlow = MutableStateFlow(DashboardPeriod.THIS_MONTH)
    private val barChartModeFlow = MutableStateFlow(BarChartMode.BY_DAY)
    private val reportFilterFlow = MutableStateFlow(
        ReportFilterState(
            dateFilter = DateHelper.toYmd(todayProvider()).let { DateFilter.ByMonth(it.year, it.month) },
            selectedCategoryKey = null
        )
    )

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategories()
        }
    }

    val uiState: StateFlow<ExpenseAppUiState> = combine(
        repository.categories,
        repository.expenses,
        settingsRepository.settings,
        dashboardPeriodFlow,
        barChartModeFlow,
        reportFilterFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val categories = values[0] as List<CategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val expenses = values[1] as List<ExpenseEntity>
        val settings = values[2] as AppSettings
        val dashPeriod = values[3] as DashboardPeriod
        val barMode = values[4] as BarChartMode
        val reportFilter = values[5] as ReportFilterState

        val today = todayProvider()
        val dashSummary = ExpenseFilterEngine.computeDashboard(
            expenses = expenses,
            categories = categories,
            period = dashPeriod,
            language = settings.language,
            todayEpochDay = today
        )
        val reportSummary = ExpenseFilterEngine.computeReport(
            expenses = expenses,
            categories = categories,
            filterState = reportFilter,
            language = settings.language,
            todayEpochDay = today
        )

        // Build complete category filter options: active categories + any historical categories in expenses
        val activeKeys = categories.map { it.key }.toSet()
        val catByKey = categories.associateBy { it.key }
        val filterOptions = mutableListOf<Pair<String, String>>()
        categories.forEach { cat ->
            val (name, _, _) = ExpenseFilterEngine.resolveCategoryMeta(
                cat.key, cat.name, catByKey, settings.language
            )
            filterOptions.add(cat.key to name)
        }
        expenses.forEach { exp ->
            if (exp.categoryKey !in activeKeys && filterOptions.none { it.first == exp.categoryKey }) {
                filterOptions.add(exp.categoryKey to exp.categoryNameSnapshot)
            }
        }

        ExpenseAppUiState(
            isLoading = false,
            settings = settings,
            categories = categories,
            allExpenses = expenses,
            dashboardPeriod = dashPeriod,
            barChartMode = barMode,
            dashboardSummary = dashSummary,
            reportFilter = reportFilter,
            reportSummary = reportSummary,
            reportFilterCategories = filterOptions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExpenseAppUiState()
    )

    fun setDashboardPeriod(period: DashboardPeriod) {
        dashboardPeriodFlow.value = period
    }

    fun setBarChartMode(mode: BarChartMode) {
        barChartModeFlow.value = mode
    }

    fun setDateFilter(dateFilter: DateFilter) {
        reportFilterFlow.value = reportFilterFlow.value.copy(dateFilter = dateFilter)
    }

    fun setCategoryFilter(categoryKey: String?) {
        reportFilterFlow.value = reportFilterFlow.value.copy(selectedCategoryKey = categoryKey)
    }

    fun filterReportsByCategory(categoryKey: String) {
        val today = DateHelper.toYmd(todayProvider())
        val periodFilter = when (dashboardPeriodFlow.value) {
            DashboardPeriod.TODAY -> DateFilter.ByDate(todayProvider())
            DashboardPeriod.THIS_MONTH -> DateFilter.ByMonth(today.year, today.month)
        }
        reportFilterFlow.value = ReportFilterState(
            dateFilter = periodFilter,
            selectedCategoryKey = categoryKey
        )
    }

    fun addExpense(
        amountText: String,
        category: CategoryEntity,
        dateEpochDay: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        val amount = amountText.trim().replace(",", "").toDoubleOrNull()
        val strings = stringsFor(uiState.value.settings.language)
        if (amount == null || amount.isNaN() || amount <= 0.0) {
            _events.tryEmit(strings.errInvalidAmount)
            return
        }
        viewModelScope.launch {
            when (
                repository.addExpense(
                    amount = amount,
                    categoryKey = category.key,
                    categoryNameSnapshot = category.name,
                    dateEpochDay = dateEpochDay,
                    note = note
                )
            ) {
                is RepoResult.Success -> {
                    _events.tryEmit(strings.savedMessage)
                    onSuccess()
                }
                is RepoResult.Error -> _events.tryEmit(strings.errInvalidAmount)
            }
        }
    }

    fun updateExpense(
        expenseId: Long,
        amountText: String,
        category: CategoryEntity?,
        fallbackCategoryKey: String,
        fallbackCategoryName: String,
        dateEpochDay: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        val amount = amountText.trim().replace(",", "").toDoubleOrNull()
        val strings = stringsFor(uiState.value.settings.language)
        if (amount == null || amount.isNaN() || amount <= 0.0) {
            _events.tryEmit(strings.errInvalidAmount)
            return
        }
        viewModelScope.launch {
            val catKey = category?.key ?: fallbackCategoryKey
            val catName = category?.name ?: fallbackCategoryName
            when (
                repository.updateExpense(
                    expenseId = expenseId,
                    amount = amount,
                    categoryKey = catKey,
                    categoryNameSnapshot = catName,
                    dateEpochDay = dateEpochDay,
                    note = note
                )
            ) {
                is RepoResult.Success -> {
                    _events.tryEmit(strings.updatedMessage)
                    onSuccess()
                }
                is RepoResult.Error -> _events.tryEmit(strings.errInvalidAmount)
            }
        }
    }

    fun deleteExpense(expenseId: Long) {
        val strings = stringsFor(uiState.value.settings.language)
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
            _events.tryEmit(strings.deletedMessage)
        }
    }

    fun addCustomCategory(name: String, colorHex: Long, iconKey: String, onSuccess: () -> Unit) {
        val strings = stringsFor(uiState.value.settings.language)
        viewModelScope.launch {
            when (val res = repository.addCustomCategory(name, colorHex, iconKey)) {
                is RepoResult.Success -> {
                    _events.tryEmit(strings.categoryAddedMessage)
                    onSuccess()
                }
                is RepoResult.Error -> {
                    val msg = when (res.messageKey) {
                        "duplicate_category" -> strings.errDuplicateCategory
                        else -> strings.errEmptyCategoryName
                    }
                    _events.tryEmit(msg)
                }
            }
        }
    }

    fun renameCategory(
        categoryKey: String,
        newName: String,
        colorHex: Long?,
        iconKey: String?,
        onSuccess: () -> Unit
    ) {
        val strings = stringsFor(uiState.value.settings.language)
        viewModelScope.launch {
            when (val res = repository.renameCategory(categoryKey, newName, colorHex, iconKey)) {
                is RepoResult.Success -> {
                    _events.tryEmit(strings.categoryRenamedMessage)
                    onSuccess()
                }
                is RepoResult.Error -> {
                    val msg = when (res.messageKey) {
                        "duplicate_category" -> strings.errDuplicateCategory
                        else -> strings.errEmptyCategoryName
                    }
                    _events.tryEmit(msg)
                }
            }
        }
    }

    fun deleteCustomCategory(categoryKey: String) {
        val strings = stringsFor(uiState.value.settings.language)
        viewModelScope.launch {
            when (repository.deleteCustomCategory(categoryKey)) {
                is RepoResult.Success -> _events.tryEmit(strings.categoryDeletedMessage)
                is RepoResult.Error -> _events.tryEmit(strings.exportFailed)
            }
        }
    }

    fun setCurrency(currencyCode: String) {
        viewModelScope.launch {
            settingsRepository.setCurrency(currencyCode)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
        }
    }

    suspend fun createBackupJson(): String {
        return repository.exportBackupJson(uiState.value.settings)
    }

    fun restoreFromBackup(jsonString: String, replaceExisting: Boolean) {
        val strings = stringsFor(uiState.value.settings.language)
        viewModelScope.launch {
            when (val res = repository.restoreBackupJson(jsonString, replaceExisting)) {
                is RepoResult.Success -> {
                    val (summary, restoredSettings) = res.data
                    if (replaceExisting && restoredSettings != null) {
                        settingsRepository.updateAll(restoredSettings)
                    }
                    _events.tryEmit(strings.restoreSuccess(summary.restoredExpenses))
                }
                is RepoResult.Error -> {
                    _events.tryEmit(strings.restoreFailed)
                }
            }
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    class Factory(
        private val repository: ExpenseRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExpenseViewModel(repository, settingsRepository) as T
        }
    }
}
