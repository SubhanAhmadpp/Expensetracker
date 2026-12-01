package com.example.domain

import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.localization.localizedCategoryName

enum class DayFilterMode {
    TODAY,
    YESTERDAY,
    DAY_OF_WEEK
}

enum class DateFilterKind {
    ALL,
    DAY,
    DATE,
    MONTH,
    QUARTER,
    YEAR,
    CUSTOM
}

sealed interface DateFilter {
    data object All : DateFilter
    data class ByDay(
        val mode: DayFilterMode = DayFilterMode.TODAY,
        val dayOfWeek: Int = 1 // 1=Mon .. 7=Sun
    ) : DateFilter
    data class ByDate(val epochDay: Long) : DateFilter
    data class ByMonth(val year: Int, val month: Int) : DateFilter
    data class ByQuarter(val year: Int, val quarter: Int) : DateFilter
    data class ByYear(val year: Int) : DateFilter
    data class CustomRange(val fromEpochDay: Long, val toEpochDay: Long) : DateFilter

    fun kind(): DateFilterKind = when (this) {
        is All -> DateFilterKind.ALL
        is ByDay -> DateFilterKind.DAY
        is ByDate -> DateFilterKind.DATE
        is ByMonth -> DateFilterKind.MONTH
        is ByQuarter -> DateFilterKind.QUARTER
        is ByYear -> DateFilterKind.YEAR
        is CustomRange -> DateFilterKind.CUSTOM
    }
}

data class ReportFilterState(
    val dateFilter: DateFilter = DateFilter.ByMonth(
        year = DateHelper.toYmd(DateHelper.todayEpochDay()).year,
        month = DateHelper.toYmd(DateHelper.todayEpochDay()).month
    ),
    val selectedCategoryKey: String? = null // null = All categories
)

data class CategoryTotal(
    val categoryKey: String,
    val displayName: String,
    val colorHex: Long,
    val iconKey: String,
    val totalAmount: Double,
    val entryCount: Int,
    val percentage: Float
)

data class FilteredReportSummary(
    val entries: List<ExpenseEntity>,
    val grandTotal: Double,
    val categoryTotals: List<CategoryTotal>
)

data class ChartBarPoint(
    val label: String,
    val amount: Double,
    val fullLabel: String
)

enum class DashboardPeriod {
    THIS_MONTH,
    TODAY
}

enum class BarChartMode {
    BY_DAY,
    BY_MONTH
}

data class DashboardSummary(
    val todayTotal: Double,
    val monthTotal: Double,
    val activePeriodTotal: Double,
    val categoryCards: List<CategoryTotal>,
    val pieSlices: List<CategoryTotal>,
    val dailyBars: List<ChartBarPoint>,
    val monthlyBars: List<ChartBarPoint>,
    val recentExpenses: List<ExpenseEntity>
)

object ExpenseFilterEngine {

    private val FALLBACK_COLORS = listOf(
        0xFF0F766E, 0xFF0284C7, 0xFFD97706, 0xFF7C3AED,
        0xFFEA580C, 0xFF0891B2, 0xFF475569, 0xFFDB2777
    )

    fun resolveCategoryMeta(
        categoryKey: String,
        snapshotName: String,
        categoriesByKey: Map<String, CategoryEntity>,
        language: AppLanguage
    ): Triple<String, Long, String> {
        val cat = categoriesByKey[categoryKey]
        return if (cat != null) {
            Triple(
                localizedCategoryName(cat.key, cat.name, language),
                cat.colorHex,
                cat.iconKey
            )
        } else {
            val fallbackColor = FALLBACK_COLORS[kotlin.math.abs(categoryKey.hashCode()) % FALLBACK_COLORS.size]
            Triple(
                localizedCategoryName(categoryKey, snapshotName, language),
                fallbackColor,
                "category"
            )
        }
    }

    fun matchesDateFilter(
        epochDay: Long,
        dateFilter: DateFilter,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): Boolean {
        return when (dateFilter) {
            is DateFilter.All -> true
            is DateFilter.ByDay -> when (dateFilter.mode) {
                DayFilterMode.TODAY -> epochDay == todayEpochDay
                DayFilterMode.YESTERDAY -> epochDay == todayEpochDay - 1L
                DayFilterMode.DAY_OF_WEEK -> DateHelper.dayOfWeek(epochDay) == dateFilter.dayOfWeek
            }
            is DateFilter.ByDate -> epochDay == dateFilter.epochDay
            is DateFilter.ByMonth -> {
                val start = DateHelper.startOfMonth(dateFilter.year, dateFilter.month)
                val end = DateHelper.endOfMonth(dateFilter.year, dateFilter.month)
                epochDay in start..end
            }
            is DateFilter.ByQuarter -> {
                val start = DateHelper.startOfQuarter(dateFilter.year, dateFilter.quarter)
                val end = DateHelper.endOfQuarter(dateFilter.year, dateFilter.quarter)
                epochDay in start..end
            }
            is DateFilter.ByYear -> {
                val start = DateHelper.startOfYear(dateFilter.year)
                val end = DateHelper.endOfYear(dateFilter.year)
                epochDay in start..end
            }
            is DateFilter.CustomRange -> {
                val start = minOf(dateFilter.fromEpochDay, dateFilter.toEpochDay)
                val end = maxOf(dateFilter.fromEpochDay, dateFilter.toEpochDay)
                epochDay in start..end
            }
        }
    }

    fun computeReport(
        expenses: List<ExpenseEntity>,
        categories: List<CategoryEntity>,
        filterState: ReportFilterState,
        language: AppLanguage,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): FilteredReportSummary {
        val categoriesByKey = categories.associateBy { it.key }
        val filtered = expenses.filter { expense ->
            val dateMatches = matchesDateFilter(expense.dateEpochDay, filterState.dateFilter, todayEpochDay)
            val categoryMatches = filterState.selectedCategoryKey == null ||
                expense.categoryKey == filterState.selectedCategoryKey
            dateMatches && categoryMatches
        }

        // Totals are computed strictly from filtered entries so they ALWAYS match!
        val grandTotal = filtered.sumOf { it.amount }

        val grouped = filtered.groupBy { it.categoryKey }
        val categoryTotals = grouped.map { (key, list) ->
            val sum = list.sumOf { it.amount }
            val sample = list.first()
            val (name, color, icon) = resolveCategoryMeta(
                categoryKey = key,
                snapshotName = sample.categoryNameSnapshot,
                categoriesByKey = categoriesByKey,
                language = language
            )
            CategoryTotal(
                categoryKey = key,
                displayName = name,
                colorHex = color,
                iconKey = icon,
                totalAmount = sum,
                entryCount = list.size,
                percentage = if (grandTotal > 0.0) ((sum / grandTotal) * 100.0).toFloat() else 0f
            )
        }.sortedByDescending { it.totalAmount }

        return FilteredReportSummary(
            entries = filtered,
            grandTotal = grandTotal,
            categoryTotals = categoryTotals
        )
    }

    fun computeDashboard(
        expenses: List<ExpenseEntity>,
        categories: List<CategoryEntity>,
        period: DashboardPeriod,
        language: AppLanguage,
        todayEpochDay: Long = DateHelper.todayEpochDay()
    ): DashboardSummary {
        val todayYmd = DateHelper.toYmd(todayEpochDay)
        val monthStart = DateHelper.startOfMonth(todayYmd.year, todayYmd.month)
        val monthEnd = DateHelper.endOfMonth(todayYmd.year, todayYmd.month)

        val todayExpenses = expenses.filter { it.dateEpochDay == todayEpochDay }
        val monthExpenses = expenses.filter { it.dateEpochDay in monthStart..monthEnd }

        val todayTotal = todayExpenses.sumOf { it.amount }
        val monthTotal = monthExpenses.sumOf { it.amount }

        val activeExpenses = when (period) {
            DashboardPeriod.TODAY -> todayExpenses
            DashboardPeriod.THIS_MONTH -> monthExpenses
        }
        val activeTotal = activeExpenses.sumOf { it.amount }

        val categoriesByKey = categories.associateBy { it.key }
        val activeGrouped = activeExpenses.groupBy { it.categoryKey }

        // Separate card for EVERY active category + any historical category present in activeExpenses
        val categoryCards = mutableListOf<CategoryTotal>()
        categories.forEach { cat ->
            val list = activeGrouped[cat.key].orEmpty()
            val sum = list.sumOf { it.amount }
            categoryCards.add(
                CategoryTotal(
                    categoryKey = cat.key,
                    displayName = localizedCategoryName(cat.key, cat.name, language),
                    colorHex = cat.colorHex,
                    iconKey = cat.iconKey,
                    totalAmount = sum,
                    entryCount = list.size,
                    percentage = if (activeTotal > 0.0) ((sum / activeTotal) * 100.0).toFloat() else 0f
                )
            )
        }
        // Append deleted custom categories that still have expenses in this period
        activeGrouped.forEach { (key, list) ->
            if (!categoriesByKey.containsKey(key)) {
                val sum = list.sumOf { it.amount }
                val (name, color, icon) = resolveCategoryMeta(
                    categoryKey = key,
                    snapshotName = list.first().categoryNameSnapshot,
                    categoriesByKey = categoriesByKey,
                    language = language
                )
                categoryCards.add(
                    CategoryTotal(
                        categoryKey = key,
                        displayName = name,
                        colorHex = color,
                        iconKey = icon,
                        totalAmount = sum,
                        entryCount = list.size,
                        percentage = if (activeTotal > 0.0) ((sum / activeTotal) * 100.0).toFloat() else 0f
                    )
                )
            }
        }

        val pieSlices = categoryCards
            .filter { it.totalAmount > 0.0 }
            .sortedByDescending { it.totalAmount }

        // Daily bar chart: last 7 days ending today
        val totalsByDay = expenses.groupBy { it.dateEpochDay }.mapValues { (_, l) -> l.sumOf { it.amount } }
        val dailyBars = (6 downTo 0).map { offset ->
            val day = todayEpochDay - offset
            val dow = DateHelper.dayOfWeek(day)
            ChartBarPoint(
                label = DateHelper.shortDayName(dow, language),
                amount = totalsByDay[day] ?: 0.0,
                fullLabel = DateHelper.formatDateWithDay(day, language)
            )
        }

        // Monthly bar chart: last 6 months ending current month
        val monthlyBars = (5 downTo 0).map { offset ->
            val (y, m) = DateHelper.shiftMonth(todayYmd.year, todayYmd.month, -offset)
            val s = DateHelper.startOfMonth(y, m)
            val e = DateHelper.endOfMonth(y, m)
            val total = expenses.filter { it.dateEpochDay in s..e }.sumOf { it.amount }
            ChartBarPoint(
                label = DateHelper.monthName(m, language, short = true),
                amount = total,
                fullLabel = "${DateHelper.monthName(m, language)} $y"
            )
        }

        return DashboardSummary(
            todayTotal = todayTotal,
            monthTotal = monthTotal,
            activePeriodTotal = activeTotal,
            categoryCards = categoryCards,
            pieSlices = pieSlices,
            dailyBars = dailyBars,
            monthlyBars = monthlyBars,
            recentExpenses = expenses.take(15)
        )
    }
}
